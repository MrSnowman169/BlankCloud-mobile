package com.mrsnowman.blankcloud.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.data.Track
import com.mrsnowman.blankcloud.link.PcLink
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.put

/**
 * The computer tab: the phone as the remote control of BlankCloud on a PC, or as its
 * karaoke screen. Works upright and on its side; wears the computer's theme and style.
 */
@Composable
fun PcTab() {
    val p = pal
    val set by Store.settings.collectAsState()
    val st by PcLink.state.collectAsState()
    val online by PcLink.online.collectAsState()
    val queue by PcLink.queue.collectAsState()
    var devices by remember { mutableStateOf(false) }
    var browse by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var karaoke by Ui::pcKaraoke // lives outside the screen: turning the phone keeps the mode

    if (set.devices.isEmpty()) { NoPc(); return }
    val dev = PcLink.active
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clip(sty.btnShape).clickable { devices = true }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Computer, null, Modifier.size(22.dp), tint = if (online) p.play else p.dim)
                Spacer(Modifier.width(8.dp))
                Column {
                    T(dev?.name ?: "—", size = 15.sp, bold = true)
                    T(S(if (online) "pc.online" else "pc.offline"), color = if (online) p.play else p.dim, size = 11.sp)
                }
            }
            if (karaoke) {
                IconBtn(Icons.Rounded.TextDecrease, tint = p.dim) { Store.update { it.copy(karaokeSize = (it.karaokeSize - 1).coerceAtLeast(1)) } }
                IconBtn(Icons.Rounded.TextIncrease, tint = p.dim) { Store.update { it.copy(karaokeSize = (it.karaokeSize + 1).coerceAtMost(4)) } }
            }
            IconBtn(Icons.Rounded.Lyrics, on = karaoke, desc = S("pc.karaoke")) { karaoke = !karaoke }
            IconBtn(Icons.AutoMirrored.Rounded.QueueMusic, desc = S("p.queue")) { showQueue = true }
            IconBtn(Icons.Rounded.LibraryMusic, desc = S("pc.browse")) { browse = true }
        }
        val s = st
        if (s == null) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = p.a); Spacer(Modifier.height(14.dp)); T(S("pc.waiting"), color = p.dim)
            }
        } else {
            val deck = Deck(s.track, s.playing && !s.paused, s.buffering, { s.posNow() }, s.dur, s.liked, s.wave, s.shuffle, s.repeat,
                if (s.track == null) S("pc.idle") else if (s.wave) "≈ " + S("p.wave") else s.qName,
                onToggle = { PcLink.cmd("play") }, onPrev = { PcLink.cmd("prev") }, onNext = { PcLink.cmd("next") }, onSeek = { PcLink.cmd("seek", it) },
                onLike = { PcLink.cmd("like") }, onWave = { PcLink.cmd("wave") }, onShuffle = { PcLink.cmd("shuffle") }, onRepeat = { PcLink.cmd("repeat") })
            // lyrics come from the computer, so the phone shows exactly the lines it sings
            val lyr by PcLink.lyrics.collectAsState()
            LaunchedEffect(karaoke, s.key) {
                if (!karaoke) return@LaunchedEffect
                while (true) {
                    PcLink.fetchLyrics()
                    val (k, state, _) = PcLink.lyrics.value
                    if (k == s.key && state != "loading") delay(20_000) else delay(1200) // keeps the PC loading while we watch
                }
            }
            DeckPane(deck, Modifier.weight(1f), lyrics = if (karaoke) ({ m ->
                LyricsView(lyr.third.takeIf { lyr.first == s.key }, if (lyr.first == s.key) lyr.second else "loading", { s.posNow() }, s.dur, set.karaokeSize, m)
            }) else null) {
                Spacer(Modifier.height(6.dp))
                VolumeRow(s.vol)
                if (!karaoke) UpNext(queue.second, queue.first)
            }
        }
    }
    if (devices) DevicesDialog { devices = false }
    if (browse) BrowseSheet { browse = false }
    if (showQueue) QueueSheet(queue.second, queue.first, { showQueue = false }) { i -> PcLink.cmd("queue") { put("i", i) } }
}

@Composable
private fun NoPc() {
    val p = pal
    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.Tv, null, Modifier.size(64.dp), tint = p.b)
        Spacer(Modifier.height(14.dp))
        T(S("pc.none"), size = 20.sp, bold = true)
        Spacer(Modifier.height(8.dp))
        T(S("pc.noneText"), color = p.dim, size = 14.sp, lines = 6, align = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        BigButton(S("ob.scan"), primary = true, icon = Icons.Rounded.QrCodeScanner) { Ui.scanAsk++ }
        Spacer(Modifier.height(10.dp))
        CodeEntry()
    }
}

/** Big − / + buttons and a slider: the volume of the computer (0…200 %, like the desktop). */
@Composable
private fun VolumeRow(vol: Int) {
    val p = pal
    var drag by remember { mutableStateOf<Float?>(null) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Icons.AutoMirrored.Rounded.VolumeDown, size = 52.dp, desc = S("pc.volume")) { PcLink.cmd("vol", (vol - 5).coerceAtLeast(0).toDouble()) }
        Slider(drag ?: vol.toFloat(), { drag = it }, Modifier.weight(1f).padding(horizontal = 6.dp), valueRange = 0f..200f,
            onValueChangeFinished = { drag?.let { PcLink.cmd("vol", it.toInt().toDouble()) }; drag = null },
            colors = SliderDefaults.colors(thumbColor = p.a, activeTrackColor = if ((drag ?: vol.toFloat()) > 100f) p.play else p.a, inactiveTrackColor = p.deep))
        T("${(drag ?: vol.toFloat()).toInt()}", Modifier.width(34.dp), color = p.text, size = 14.sp, bold = true, align = TextAlign.Center)
        IconBtn(Icons.AutoMirrored.Rounded.VolumeUp, size = 52.dp, desc = S("pc.volume")) { PcLink.cmd("vol", (vol + 5).coerceAtMost(200).toDouble()) }
    }
}

/** What was just played and what comes next, right on the remote. */
@Composable
private fun UpNext(q: List<Track>, idx: Int) {
    val p = pal
    if (q.isEmpty() || idx < 0) return
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        q.getOrNull(idx - 1)?.let { t ->
            T(S("p.before"), color = p.dim, size = 11.sp, bold = true, upper = true)
            Row(Modifier.fillMaxWidth().clickable { PcLink.cmd("queue") { put("i", idx - 1) } }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Thumb(t.cover, 30.dp); Spacer(Modifier.width(10.dp)); T(t.display, Modifier.weight(1f), color = p.dim, size = 13.sp)
            }
        }
        val next = q.drop(idx + 1).take(3)
        if (next.isNotEmpty()) T(S("p.next"), Modifier.padding(top = 4.dp), color = p.dim, size = 11.sp, bold = true, upper = true)
        next.forEachIndexed { k, t ->
            Row(Modifier.fillMaxWidth().clickable { PcLink.cmd("queue") { put("i", idx + 1 + k) } }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Thumb(t.cover, 30.dp); Spacer(Modifier.width(10.dp)); T(t.display, Modifier.weight(1f), size = 13.sp)
            }
        }
    }
}

@Composable
private fun DevicesDialog(onDismiss: () -> Unit) {
    val p = pal
    val set by Store.settings.collectAsState()
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(sty.shape).background(lerp(p.bg, p.deep, 0.8f)).padding(vertical = 14.dp)) {
            T(S("pc.title"), Modifier.padding(horizontal = 20.dp, vertical = 6.dp), color = p.a, size = 17.sp, bold = true, upper = true)
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                itemsIndexed(set.devices) { _, d ->
                    Row(Modifier.fillMaxWidth().clickable { PcLink.activate(d.id); onDismiss() }.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Computer, null, Modifier.size(22.dp), tint = if (d.id == set.activeDevice) p.play else p.dim)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) { T(d.name, size = 16.sp, bold = d.id == set.activeDevice); T(d.hosts.firstOrNull().orEmpty(), color = p.dim, size = 12.sp) }
                        T(S("pc.forget"), Modifier.clickable { PcLink.forget(d.id) }.padding(8.dp), color = p.dim, size = 13.sp)
                    }
                }
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton(S("pc.add"), primary = true, icon = Icons.Rounded.QrCodeScanner) { onDismiss(); Ui.scanAsk++ }
                CodeEntry()
                ConnectHelp(Modifier.heightIn(max = 190.dp).verticalScroll(rememberScrollState()).padding(horizontal = 4.dp))
            }
        }
    }
}

/** The pull-up drawer: the computer's playlists and its search. A tap plays on the computer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowseSheet(onDismiss: () -> Unit) {
    val p = pal
    val lib by PcLink.library.collectAsState()
    val st by PcLink.state.collectAsState()
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<Int?>(null) }
    var q by remember { mutableStateOf("") }
    var res by remember { mutableStateOf<List<Track>?>(null) }
    var busy by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = lerp(p.bg, p.deep, 0.85f), contentColor = p.text) {
        Column(Modifier.fillMaxHeight(0.86f).navigationBarsPadding()) {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(S("lib.playlists") to Icons.Rounded.LibraryMusic, S("tab.search") to Icons.Rounded.Search).forEachIndexed { i, (name, _) ->
                    T(name, Modifier.clip(sty.btnShape).background(if (tab == i) p.a else p.panel).clickable { tab = i; open = null }.padding(horizontal = 14.dp, vertical = 8.dp),
                        color = if (tab == i) p.bg else p.dim, size = 14.sp, bold = tab == i, upper = true)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (tab == 0) {
                val o = open
                val pl = o?.let { lib.getOrNull(it) }
                if (pl == null) LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(lib) { i, l ->
                        Row(Modifier.fillMaxWidth().clickable { open = i }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (i == 0) Icons.Rounded.Favorite else Icons.AutoMirrored.Rounded.QueueMusic, null, Modifier.size(24.dp), tint = if (i == 0) p.play else p.b)
                            Spacer(Modifier.width(14.dp))
                            Column { T(l.name, size = 16.sp); T(S("tracks", l.tracks.size), color = p.dim, size = 12.sp) }
                        }
                    }
                } else {
                    T("‹ " + pl.name, Modifier.fillMaxWidth().clickable { open = null }.padding(horizontal = 16.dp, vertical = 8.dp), color = p.a, size = 16.sp, bold = true)
                    val playable = pl.tracks.filter { it.kind.isEmpty() }
                    LazyColumn(Modifier.fillMaxSize()) {
                        itemsIndexed(playable) { i, t -> TrackRow(t, i, current = st?.key == t.key) { PcLink.cmd("list") { put("pl", o); put("i", pl.tracks.indexOf(t)) } } }
                    }
                }
            } else {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    Field(q, { q = it }, S("pc.searchPc"), leading = Icons.Rounded.Search) {
                        if (q.isNotBlank()) { busy = true; scope.launch { res = runCatching { PcLink.search(q.trim()) }.getOrDefault(emptyList()); busy = false } }
                    }
                }
                val r = res
                when {
                    busy -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = p.a) }
                    r != null && r.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { T(S("s.none"), color = p.dim) }
                    r != null -> LazyColumn(Modifier.fillMaxSize()) {
                        itemsIndexed(r) { i, t -> TrackRow(t, i, current = st?.key == t.key) { PcLink.playOnPc(r, i, q) } }
                    }
                }
            }
        }
    }
}
