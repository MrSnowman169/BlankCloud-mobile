package com.mrsnowman.blankcloud.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrsnowman.blankcloud.data.Playlist
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.data.Track
import com.mrsnowman.blankcloud.link.PcLink
import com.mrsnowman.blankcloud.net.Sources
import com.mrsnowman.blankcloud.player.Folder
import com.mrsnowman.blankcloud.player.Local
import com.mrsnowman.blankcloud.player.Player
import kotlinx.coroutines.launch

@Composable
fun Header(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    val p = pal
    Row(Modifier.fillMaxWidth().padding(start = if (onBack != null) 4.dp else 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, onClick = onBack)
        T(title, Modifier.weight(1f), color = p.a, size = 22.sp, bold = true, upper = true)
        actions()
    }
}

/** The switch between the two players: online sources and your own files. */
@Composable
fun ModeSwitch() {
    val p = pal
    val set by Store.settings.collectAsState()
    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(sty.btnShape.let { if (sty == Style.Zen || sty == Style.Cosmos) androidx.compose.foundation.shape.RoundedCornerShape(24.dp) else it }).background(p.panel).padding(4.dp)) {
        listOf(false to ("mode.online" to Icons.Rounded.Cloud), true to ("mode.local" to Icons.Rounded.PhoneAndroid)).forEach { (local, v) ->
            val on = set.localMode == local
            Row(Modifier.weight(1f).clip(sty.btnShape.let { if (sty == Style.Zen || sty == Style.Cosmos) androidx.compose.foundation.shape.RoundedCornerShape(20.dp) else it }).background(if (on) p.a else androidx.compose.ui.graphics.Color.Transparent)
                .clickable { Store.update { it.copy(localMode = local) }; Ui.openList = null; Ui.openFolder = null }.padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(v.second, null, Modifier.size(18.dp), tint = if (on) p.bg else p.dim)
                Spacer(Modifier.width(8.dp))
                T(S(v.first), color = if (on) p.bg else p.dim, size = 14.sp, bold = on, upper = true)
            }
        }
    }
}

@Composable
fun HomeTab() {
    val set by Store.settings.collectAsState()
    Column(Modifier.fillMaxSize()) {
        val list = Ui.openList
        val folder = Ui.openFolder
        when {
            !set.localMode && list != null -> PlaylistView(list)
            set.localMode && folder != null -> FolderView(folder)
            else -> {
                Header("BlankCloud")
                ModeSwitch()
                if (set.localMode) LocalHome() else OnlineHome()
            }
        }
    }
}

@Composable
private fun RowItem(icon: ImageVector, title: String, sub: String = "", tint: androidx.compose.ui.graphics.Color = pal.b, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    val p = pal
    @OptIn(ExperimentalFoundationApi::class)
    Row(Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLong).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(26.dp), tint = tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            T(title, size = 16.sp)
            if (sub.isNotEmpty()) T(sub, color = p.dim, size = 12.sp)
        }
    }
}

@Composable
private fun Section(title: String) {
    T(title, Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp), color = pal.dim, size = 12.sp, bold = true, upper = true, spacing = 1.5.sp)
}

@Composable
private fun OnlineHome() {
    val p = pal
    val lib by Store.library.collectAsState()
    val pcOnline by PcLink.online.collectAsState()
    val scope = rememberCoroutineScope()
    var newPl by remember { mutableStateOf(false) }
    var imp by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf("") }
    var del by remember { mutableStateOf<Int?>(null) }
    LazyColumn(Modifier.fillMaxSize()) {
        item { Section(S("lib.playlists")) }
        itemsIndexed(lib.playlists) { i, pl ->
            RowItem(if (i == 0) Icons.Rounded.Favorite else Icons.Rounded.QueueMusic, pl.name, S("tracks", pl.tracks.size), tint = if (i == 0) p.play else p.b,
                onLong = if (i > 0) ({ del = i }) else null) { Ui.openList = i }
        }
        item {
            Spacer(Modifier.height(8.dp))
            RowItem(Icons.Rounded.Add, S("lib.new"), tint = p.a) { newPl = true }
            RowItem(Icons.Rounded.Link, S("lib.import"), tint = p.a) { imp = true }
            if (PcLink.active != null) RowItem(Icons.Rounded.Computer, S("lib.fromPc"), if (pcOnline) PcLink.active?.name.orEmpty() else S("pc.offline"), tint = p.a) {
                scope.launch { runCatching { PcLink.importLibrary() }.onSuccess { Ui.say(S("lib.fromPcDone", it)) }.onFailure { Ui.say(S("pc.err.net")) } }
            }
            if (busy.isNotEmpty()) Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), color = p.a, strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)); T(busy, color = p.dim, size = 13.sp)
            }
        }
    }
    if (newPl) InputDialog(S("lib.new"), S("name"), "", { newPl = false }) { n -> newPl = false; Store.addList(Playlist(name = n)) }
    if (imp) InputDialog(S("lib.import"), S("lib.importHint"), "", { imp = false }) { link ->
        imp = false
        scope.launch {
            busy = S("lib.importing", 0)
            runCatching { Sources.import(link) { n -> busy = S("lib.importing", n) } }
                .onSuccess { Store.addList(it); Ui.say(S("lib.imported", it.name, it.tracks.size)) }
                .onFailure { Ui.say(S("error") + ": " + (it.message ?: "").take(80)) }
            busy = ""
        }
    }
    del?.let { i ->
        PickDialog(lib.playlists.getOrNull(i)?.name.orEmpty(), listOf(S("delete"), S("cancel")), { del = null }) { k -> if (k == 0) Store.removeList(i); del = null }
    }
}

@Composable
private fun ListActions(tracks: List<Track>, name: String) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton(S("m.play"), Modifier.weight(1f), primary = true, icon = Icons.Rounded.PlayArrow) { if (tracks.isNotEmpty()) { Player.play(tracks, 0, name); Ui.player = true } }
        BigButton(S("p.shuffle"), Modifier.weight(1f), icon = Icons.Rounded.Shuffle) { if (tracks.isNotEmpty()) { Player.setModes(true, Player.state.value.repeat); Player.play(tracks, tracks.indices.random(), name) } }
    }
}

@Composable
private fun PlaylistView(i: Int) {
    val lib by Store.library.collectAsState()
    val st by Player.state.collectAsState()
    val pl = lib.playlists.getOrNull(i) ?: run { Ui.openList = null; return }
    Header(pl.name, onBack = { Ui.openList = null })
    T(S("tracks", pl.tracks.size), Modifier.padding(horizontal = 16.dp), color = pal.dim, size = 12.sp)
    ListActions(pl.tracks, pl.name)
    if (pl.tracks.isEmpty()) Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { T(S("lib.emptyList"), color = pal.dim, lines = 4, align = TextAlign.Center) }
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(pl.tracks, key = { k, t -> "$k${t.key}" }) { k, t ->
            TrackRow(t, k, current = st.track?.key == t.key, onMore = { Ui.menu = MenuReq(t, list = i, all = pl.tracks, index = k, name = pl.name) }) { Player.play(pl.tracks, k, pl.name) }
        }
    }
}

@Composable
fun SearchTab() {
    val p = pal
    val set by Store.settings.collectAsState()
    val st by Player.state.collectAsState()
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var res by remember { mutableStateOf<List<Track>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    fun run() {
        if (q.isBlank()) return
        focus.clearFocus()
        busy = true; err = ""
        scope.launch {
            if (set.localMode) {
                val w = q.trim().lowercase()
                res = Local.all().filter { w in it.title.lowercase() || w in it.artist.lowercase() }
            } else runCatching { Sources.search(set.searchSrc, q.trim()) }.onSuccess { res = it }.onFailure { err = it.message ?: S("noNet"); res = emptyList() }
            busy = false
        }
    }
    Column(Modifier.fillMaxSize()) {
        Header(S("tab.search"))
        Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { Field(q, { q = it }, S(if (set.localMode) "s.localHint" else "s.hint"), leading = Icons.Rounded.Search) { run() } }
        if (!set.localMode) Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ytm" to "YT Music", "yt" to "YouTube", "sc" to "SoundCloud").forEach { (id, name) ->
                val on = set.searchSrc == id
                T(name, Modifier.clip(sty.btnShape).background(if (on) p.a else p.panel).clickable { Store.update { it.copy(searchSrc = id) }; if (q.isNotBlank()) run() }.padding(horizontal = 12.dp, vertical = 7.dp),
                    color = if (on) p.bg else p.dim, size = 13.sp, bold = on)
            }
        }
        val r = res
        when {
            busy -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = p.a) }
            r == null -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { T(S(if (set.localMode) "s.localHint" else "s.start"), color = p.dim, lines = 3, align = TextAlign.Center) }
            r.isEmpty() -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { T(if (err.isNotEmpty()) S("error") + ": " + err.take(120) else S("s.none"), color = p.dim, lines = 4, align = TextAlign.Center) }
            else -> LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(r) { k, t ->
                    TrackRow(t, k, current = st.track?.key == t.key, onMore = { Ui.menu = MenuReq(t, all = r, index = k, name = q) }) { Player.play(r, k, q) }
                }
            }
        }
    }
}

// ---------- own files ----------

@Composable
private fun LocalHome() {
    val p = pal
    val rev by Local.rev.collectAsState()
    var granted by remember { mutableStateOf(Local.hasMediaPermission()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val own = remember(rev) { Local.ownFolders() }
    val dev = remember(rev, granted) { Local.deviceFolders() }
    var newF by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<Folder?>(null) }
    LazyColumn(Modifier.fillMaxSize()) {
        item { T(S("l.formats"), Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = p.dim, size = 12.sp, lines = 2) }
        item { Section(S("l.myFolders")) }
        itemsIndexed(own) { _, f ->
            RowItem(if (f.name == Local.DOWNLOADS) Icons.Rounded.Download else Icons.Rounded.Folder, f.name, S("tracks", f.count), tint = if (f.name == Local.DOWNLOADS) p.play else p.b,
                onLong = if (f.name != Local.DOWNLOADS) ({ del = f }) else null) { Ui.openFolder = f }
        }
        item { RowItem(Icons.Rounded.CreateNewFolder, S("l.newFolder"), tint = p.a) { newF = true } }
        item { Section(S("l.onDevice")) }
        if (!granted) item {
            T(S("l.permText"), Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = p.dim, size = 13.sp, lines = 4)
            Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                BigButton(S("l.perm"), icon = Icons.Rounded.FolderOpen) { ask.launch(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE) }
            }
        }
        itemsIndexed(dev) { _, f -> RowItem(Icons.Rounded.FolderOpen, f.name, S("tracks", f.count), tint = p.c) { Ui.openFolder = f } }
        if (granted && dev.isEmpty()) item { T(S("empty"), Modifier.padding(16.dp), color = p.dim, size = 13.sp) }
    }
    if (newF) InputDialog(S("l.newFolder"), S("name"), "", { newF = false }) { n -> newF = false; Local.createFolder(n) }
    del?.let { f -> PickDialog(S("l.delFolder", f.name), listOf(S("delete"), S("cancel")), { del = null }) { k -> if (k == 0) Local.deleteFolder(f); del = null } }
}

@Composable
private fun FolderView(f: Folder) {
    val p = pal
    val rev by Local.rev.collectAsState()
    val st by Player.state.collectAsState()
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf<List<Track>?>(null) }
    LaunchedEffect(f.path, rev) { tracks = Local.tracks(f) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch { Ui.say(S("l.added", Local.importFiles(uris, f.name))) }
    }
    Header(f.name, onBack = { Ui.openFolder = null }) {
        if (f.own) IconBtn(Icons.Rounded.UploadFile, tint = p.a, desc = S("l.addFiles")) { pick.launch(arrayOf("audio/*", "application/ogg", "application/octet-stream")) }
    }
    val ts = tracks
    if (ts == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = p.a) }; return }
    T(S("tracks", ts.size), Modifier.padding(horizontal = 16.dp), color = p.dim, size = 12.sp)
    ListActions(ts, f.name)
    if (ts.isEmpty()) Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        T(S("l.emptyFolder"), color = p.dim, lines = 4, align = TextAlign.Center)
        if (f.own) { Spacer(Modifier.height(16.dp)); BigButton(S("l.addFiles"), primary = true, icon = Icons.Rounded.UploadFile) { pick.launch(arrayOf("audio/*", "application/ogg", "application/octet-stream")) } }
    }
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(ts, key = { _, t -> t.url }) { k, t ->
            // for a local file the line under the title says what it really is: FLAC · 96 kHz · 24 bit
            TrackRow(t, k, current = st.track?.key == t.key, sub = listOf(t.artist, t.query).filter { it.isNotBlank() }.joinToString(" · "),
                onMore = { Ui.menu = MenuReq(t, folder = f, all = ts, index = k, name = f.name) }) { Player.play(ts, k, f.name) }
        }
    }
}

// ---------- the track menu ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackMenu(m: MenuReq) {
    val p = pal
    val t = m.t
    val lib by Store.library.collectAsState()
    val jobs by Local.jobs.collectAsState()
    val pcOnline by PcLink.online.collectAsState()
    var addTo by remember { mutableStateOf(false) }
    var moveTo by remember { mutableStateOf(false) }
    val close = { Ui.menu = null }
    ModalBottomSheet(onDismissRequest = close, containerColor = lerp(p.bg, p.deep, 0.85f), contentColor = p.text) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Thumb(t.cover, 54.dp); Spacer(Modifier.width(12.dp))
                Column { T(t.title, size = 17.sp, bold = true, lines = 2); T(t.artist, color = p.dim, size = 13.sp) }
            }
            RowItem(Icons.Rounded.PlayArrow, S("m.play"), tint = p.a) { Player.play(m.all.ifEmpty { listOf(t) }, m.index, m.name); close() }
            val liked = lib.playlists.first().tracks.any { it.key == t.key }
            RowItem(Icons.Rounded.Favorite, S(if (liked) "m.unlike" else "m.like"), tint = p.play) { Store.toggleLike(t); close() }
            RowItem(Icons.AutoMirrored.Rounded.PlaylistAdd, S("m.add")) { addTo = true }
            if (m.list > 0) RowItem(Icons.Rounded.Delete, S("m.remove")) { Store.editList(m.list) { pl -> pl.copy(tracks = pl.tracks.filter { it.key != t.key }) }; close() }
            if (!t.isLocal) {
                RowItem(Icons.Rounded.Waves, S("m.wave")) { Player.toggleWave(t); if (!Player.state.value.wave) Player.toggleWave(t); close() }
                val job = jobs[t.key]
                RowItem(Icons.Rounded.Download, if (job != null) S("m.downloading", (job * 100).toInt()) else S("m.download"), tint = p.play) {
                    if (job == null) Local.download(t) { ok -> Ui.say(S(if (ok) "m.downloaded" else "m.downloadFail", t.title)) }
                    close()
                }
                if (pcOnline) RowItem(Icons.Rounded.Computer, S("m.toPc")) { PcLink.playOnPc(m.all.ifEmpty { listOf(t) }, m.all.filter { !it.isLocal }.indexOfFirst { it.key == t.key }.coerceAtLeast(0), m.name); Ui.tab = 2; close() }
            } else if (Local.isOwn(t)) {
                RowItem(Icons.Rounded.DriveFileMove, S("m.move")) { moveTo = true }
                RowItem(Icons.Rounded.Delete, S("m.deleteFile")) { Local.delete(t); close() }
            }
        }
    }
    if (addTo) PickDialog(S("m.add"), lib.playlists.map { it.name }, { addTo = false }) { i -> Store.addTo(i, t); Ui.say(S("m.added", lib.playlists[i].name)); addTo = false; close() }
    if (moveTo) {
        val fs = remember { Local.ownFolders().filter { it.path != m.folder?.path } }
        PickDialog(S("m.move"), fs.map { it.name }, { moveTo = false }) { i -> if (Local.move(t, fs[i].name)) Ui.say(S("l.moved", fs[i].name)); moveTo = false; close() }
    }
}
