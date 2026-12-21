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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.animation.togetherWith
import com.mrsnowman.blankcloud.net.Ytm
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
import com.mrsnowman.blankcloud.player.Recs
import kotlinx.coroutines.launch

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
    val list = Ui.openList
    val folder = Ui.openFolder
    // a playlist opens in both modes: "Playlists from PC" live in the local one
    val rec = Ui.openRec
    val key = when { list != null -> "l$list"; rec != null && !set.localMode -> "r$rec"; set.localMode && folder != null -> "f" + folder.path; else -> if (set.localMode) "home-local" else "home" }
    val noMove = still
    androidx.compose.animation.AnimatedContent(key, transitionSpec = {
        val dir = if (targetState.startsWith("home")) -1 else 1
        maybe(noMove, (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(240)) { it / 6 * dir } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(240))) togetherWith
            (androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(180)) { -it / 6 * dir } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150))))
    }, label = "home") { k ->
        Column(Modifier.fillMaxSize()) {
            when {
                k.startsWith("l") -> PlaylistView(k.drop(1).toIntOrNull() ?: 0)
                k.startsWith("r") -> RecView(k.drop(1).toIntOrNull() ?: 0)
                k.startsWith("f") -> (folder ?: remember { folder })?.let { FolderView(it) }
                else -> {
                    Header("BlankCloud", logo = true)
                    ModeSwitch()
                    if (k == "home-local") LocalHome() else OnlineHome()
                }
            }
        }
    }
}

/** What can be done with a whole playlist: send it to the computer, rename, delete. */
@Composable
private fun PlaylistMenu(i: Int, onClose: () -> Unit) {
    val lib by Store.library.collectAsState()
    val online by PcLink.online.collectAsState()
    val scope = rememberCoroutineScope()
    val pl = lib.playlists.getOrNull(i) ?: run { onClose(); return }
    var rename by remember { mutableStateOf(false) }
    val items = buildList { if (PcLink.active != null) add("send"); if (i > 0) { add("rename"); add("delete") } }
    if (rename) InputDialog(S("rename"), S("name"), pl.name, { rename = false; onClose() }) { n -> Store.renameList(i, n); rename = false; onClose() }
    else PickDialog(pl.name, items.map { S("pl.$it") } + S("cancel"), onClose) { k ->
        when (items.getOrNull(k)) {
            "send" -> {
                if (!online) Ui.say(S("pl.sendOff"))
                else scope.launch { Ui.say(if (PcLink.sendList(pl, liked = i == 0)) S("pl.sent", pl.name, PcLink.active?.name.orEmpty()) else S("pl.sendFail")) }
                onClose()
            }
            "rename" -> rename = true
            "delete" -> { Store.removeList(i); if (Ui.openList == i) Ui.openList = null; onClose() }
            else -> onClose()
        }
    }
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
    val liked = lib.playlists.firstOrNull()
    val rest = lib.playlists.drop(1)
    val recsOn = Store.settings.collectAsState().value.recs
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 18.dp)) {
        if (liked != null) item {
            LikedHero(liked, onMenu = { del = 0 }, onPlay = { if (liked.tracks.isNotEmpty()) { Player.play(liked.tracks, 0, liked.name); Ui.player = true } else Ui.openList = 0 }) { Ui.openList = 0 }
        }
        item {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTile(Icons.Rounded.Add, S("lib.newShort"), Modifier.weight(1f).fillMaxHeight(), index = 1) { newPl = true }
                ActionTile(Icons.Rounded.Link, S("lib.importShort"), Modifier.weight(1f).fillMaxHeight(), index = 2) { imp = true }
                if (PcLink.active != null) ActionTile(Icons.Rounded.Computer, S("lib.fromPcShort"), Modifier.weight(1f).fillMaxHeight(), index = 3) {
                    if (!pcOnline) Ui.say(S("pc.offline"))
                    else scope.launch { runCatching { PcLink.importLibrary() }.onSuccess { Ui.say(S("lib.fromPcDone", it)) }.onFailure { Ui.say(S("pc.err.net")) } }
                }
            }
            if (busy.isNotEmpty()) Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), color = p.a, strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)); T(busy, color = p.dim, size = 13.sp)
            }
        }
        item { Section(S("lib.playlists")) }
        if (rest.isEmpty()) item { T(S("lib.noLists"), Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 18.dp), color = p.dim, size = 13.sp, lines = 3, align = TextAlign.Center) }
        val rows = rest.indices.chunked(2)
        itemsIndexed(rows) { r, pair ->
            Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { k -> PlaylistCard(rest[k], 4 + r * 2, Modifier.weight(1f), onMenu = { del = k + 1 }) { Ui.openList = k + 1 } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (recsOn) item { RecsBlock() }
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
    del?.let { i -> PlaylistMenu(i) { del = null } }
}

/** The two recommendation lists under the playlists, as on the desktop: "★ For you" and "★ You may like". */
@Composable
private fun RecsBlock() {
    val p = pal
    val r by Recs.lists.collectAsState()
    val loading by Recs.loading.collectAsState()
    Section(S("rec.title"))
    if (r.empty) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (loading) { CircularProgressIndicator(Modifier.size(16.dp), color = p.a, strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)) }
            T(S(if (loading) "rec.loading" else "rec.empty"), color = p.dim, size = 13.sp, lines = 3, align = TextAlign.Center)
        }
        return
    }
    Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(r.similar, r.fresh).forEachIndexed { k, tracks ->
            if (tracks.isEmpty()) Spacer(Modifier.weight(1f))
            else PlaylistCard(Playlist(name = recName(k), tracks = tracks), 8 + k, Modifier.weight(1f), onMenu = null) { Ui.openRec = k }
        }
    }
}

private fun recName(k: Int) = "★ " + S(if (k == 0) "rec.forYou" else "rec.mayLike")

/** A recommendation list: play it, shuffle it, add its tracks anywhere; it cannot be edited. */
@Composable
private fun RecView(k: Int) {
    val r by Recs.lists.collectAsState()
    val st by Player.state.collectAsState()
    val tracks = if (k == 0) r.similar else r.fresh
    val name = recName(k)
    Header(name, onBack = { Ui.openRec = null })
    T(listInfo(tracks) + " · " + S("rec.readOnly"), Modifier.padding(horizontal = if (sty == Style.Zen) 28.dp else 16.dp), color = pal.dim, size = 12.sp, lines = 2)
    ListActions(tracks, name)
    if (tracks.isEmpty()) Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { T(S("rec.empty"), color = pal.dim, lines = 4, align = TextAlign.Center) }
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(tracks, key = { i, t -> "$i${t.key}" }) { i, t ->
            TrackRow(t, i, current = st.track?.key == t.key, onMore = { Ui.menu = MenuReq(t, all = tracks, index = i, name = name) }) { tapTrack(tracks, i, name) }
        }
    }
}

@Composable
private fun ListActions(tracks: List<Track>, name: String) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton(S("m.play"), Modifier.weight(1f), primary = true, icon = Icons.Rounded.PlayArrow) { if (tracks.isNotEmpty()) { Player.play(tracks, 0, name); Ui.player = true } }
        BigButton(S("p.shuffle"), Modifier.weight(1f), icon = Icons.Rounded.Shuffle) { if (tracks.isNotEmpty()) { Player.setModes(true, Player.state.value.repeat); Player.play(tracks, tracks.indices.random(), name) } }
    }
}

/** "Download the playlist": the whole list goes to the phone, two tracks at a time, with a bar. */
@Composable
private fun ListDownload(tracks: List<Track>, name: String) {
    val p = pal
    val rev by Local.rev.collectAsState()
    val batches by Local.batches.collectAsState()
    val jobs by Local.jobs.collectAsState()
    val online = tracks.filter { it.kind.isEmpty() && !it.isLocal }.distinctBy { it.key }
    if (online.isEmpty()) return
    val saved = remember(rev, online) { online.count { Local.isSaved(it) } }
    val b = batches[name]
    if (b != null && !b.finished) {
        // the running tracks count by their own progress, so the bar moves inside a long track too
        val partial = online.sumOf { (jobs[it.key] ?: 0f).toDouble() }.toFloat()
        val frac = ((b.done + partial) / b.total.coerceAtLeast(1)).coerceIn(0f, 1f)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            T(S("pl.downloading", b.done, b.total), color = p.dim, size = 12.sp)
            Spacer(Modifier.height(5.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp)).background(p.panel)) {
                Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(p.play))
            }
        }
    } else if (saved >= online.size) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Download, null, Modifier.size(16.dp), tint = p.play); Spacer(Modifier.width(6.dp))
            T(S("pl.allSaved"), color = p.dim, size = 12.sp)
        }
    } else {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            BigButton(if (saved > 0) S("pl.downloadRest", online.size - saved) else S("pl.download"), icon = Icons.Rounded.Download) {
                Local.downloadAll(tracks, name) { r ->
                    Ui.say(if (r.failed > 0) S("pl.downloadPart", r.done - r.failed, r.total) else S("pl.downloadDone", name))
                }
            }
        }
    }
}

@Composable
private fun PlaylistView(i: Int) {
    val lib by Store.library.collectAsState()
    val st by Player.state.collectAsState()
    val pl = lib.playlists.getOrNull(i) ?: return
    var menu by remember { mutableStateOf(false) }
    Header(pl.name, onBack = { Ui.openList = null }) { IconBtn(Icons.Rounded.MoreVert, tint = pal.dim) { menu = true } }
    if (menu) PlaylistMenu(i) { menu = false }
    T(listInfo(pl.tracks), Modifier.padding(horizontal = if (sty == Style.Zen) 28.dp else 16.dp), color = pal.dim, size = 12.sp)
    ListActions(pl.tracks, pl.name)
    ListDownload(pl.tracks, pl.name)
    if (pl.tracks.isEmpty()) Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { T(S("lib.emptyList"), color = pal.dim, lines = 4, align = TextAlign.Center) }
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(pl.tracks, key = { k, t -> "$k${t.key}" }) { k, t ->
            TrackRow(t, k, current = st.track?.key == t.key, onMore = { Ui.menu = MenuReq(t, list = i, all = pl.tracks, index = k, name = pl.name) }) { tapTrack(pl.tracks, k, pl.name) }
        }
    }
}

/** The search lives outside the screen: opening an artist or an album from the results and coming back keeps them. */
object SearchState {
    var q by mutableStateOf("")
    var res by mutableStateOf<List<Track>?>(null)
    var busy by mutableStateOf(false)
    var err by mutableStateOf("")
    var kind by mutableStateOf("all")
    var asked = 0
}

@Composable
fun SearchTab() {
    val p = pal
    val set by Store.settings.collectAsState()
    val st by Player.state.collectAsState()
    val scope = rememberCoroutineScope()
    val ss = SearchState
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val kb = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val kinds = if (set.searchSrc == "ytm") listOf("all", "songs", "albums", "playlists", "artists") else listOf("songs", "playlists", "artists")
    val kind = ss.kind.takeIf { it in kinds } ?: kinds.first()
    fun run(src: String = set.searchSrc, k: String = kind) {
        val q = ss.q.trim()
        if (q.isEmpty()) return
        focus.clearFocus(); kb?.hide()
        ss.busy = true; ss.err = ""
        val n = ++ss.asked
        scope.launch {
            val r = runCatching {
                when {
                    set.localMode -> q.lowercase().let { w -> Local.all().filter { w in it.title.lowercase() || w in it.artist.lowercase() } }
                    src == "ytm" -> when (k) {
                        "all" -> runCatching { Sources.withIo { Ytm.searchAll(q) } }.getOrNull()?.takeIf { it.isNotEmpty() } ?: Sources.search("ytm", q)
                        "songs" -> runCatching { Ytm.search(q, "songs") }.getOrNull()?.takeIf { it.isNotEmpty() } ?: Sources.search("ytm", q)
                        else -> Ytm.search(q, k)
                    }
                    else -> Sources.searchKind(src, q, if (k == "songs" || k == "all") "tracks" else k)
                }
            }
            if (n != ss.asked) return@launch // a newer search is already running
            r.onSuccess { ss.res = it }.onFailure { ss.err = it.message ?: S("noNet"); ss.res = emptyList() }
            ss.busy = false
        }
    }
    Column(Modifier.fillMaxSize()) {
        Header(S("tab.search"))
        Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { Field(ss.q, { ss.q = it }, S(if (set.localMode) "s.localHint" else "s.hint"), leading = Icons.Rounded.Search) { run() } }
        if (!set.localMode) {
            Chips(listOf("ytm" to "YT Music", "yt" to "YouTube", "sc" to "SoundCloud"), set.searchSrc, Modifier.padding(horizontal = 16.dp)) { id ->
                Store.update { it.copy(searchSrc = id) }
                run(id, ss.kind.takeIf { k -> k in (if (id == "ytm") listOf("all", "songs", "albums", "playlists", "artists") else listOf("songs", "playlists", "artists")) } ?: if (id == "ytm") "all" else "songs")
            }
            Chips(kinds.map { it to S("kind.$it") }, kind, Modifier.padding(horizontal = 16.dp)) { k -> ss.kind = k; run(k = k) }
        }
        val r = ss.res
        when {
            ss.busy -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = p.a) }
            r == null -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { T(S(if (set.localMode) "s.localHint" else "s.start"), color = p.dim, lines = 3, align = TextAlign.Center) }
            r.isEmpty() -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { T(if (ss.err.isNotEmpty()) S("error") + ": " + ss.err.take(120) else S("s.none"), color = p.dim, lines = 4, align = TextAlign.Center) }
            else -> {
                val tracks = r.filter { it.kind.isEmpty() }
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(r) { k, t ->
                        TrackRow(t, if (t.kind.isEmpty()) tracks.indexOf(t) else -1, current = st.track?.key == t.key && t.kind.isEmpty(),
                            onMore = if (t.kind.isEmpty()) ({ Ui.menu = MenuReq(t, all = tracks, index = tracks.indexOf(t), name = ss.q) }) else null) { tapTrack(r, k, ss.q) }
                    }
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
    val library by Store.library.collectAsState()
    val pcLists = library.playlists.withIndex().filter { it.value.origin.startsWith(Store.PC_PLAYLIST) }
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
        if (pcLists.isNotEmpty()) item { Section(S("pc.savedLists")) }
        itemsIndexed(pcLists) { _, (index, list) ->
            RowItem(Icons.Rounded.Computer, list.name, S("tracks", list.tracks.size), tint = p.a) { Ui.openList = index }
        }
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
    T(listInfo(ts), Modifier.padding(horizontal = if (sty == Style.Zen) 28.dp else 16.dp), color = p.dim, size = 12.sp)
    ListActions(ts, f.name)
    if (ts.isEmpty()) Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        T(S("l.emptyFolder"), color = p.dim, lines = 4, align = TextAlign.Center)
        if (f.own) { Spacer(Modifier.height(16.dp)); BigButton(S("l.addFiles"), primary = true, icon = Icons.Rounded.UploadFile) { pick.launch(arrayOf("audio/*", "application/ogg", "application/octet-stream")) } }
    }
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(ts, key = { _, t -> t.url }) { k, t ->
            // for a local file the line under the title says what it really is: FLAC · 96 kHz · 24 bit
            TrackRow(t, k, current = st.track?.key == t.key, sub = listOf(t.artist, t.query).filter { it.isNotBlank() }.joinToString(" · "),
                onMore = { Ui.menu = MenuReq(t, folder = f, all = ts, index = k, name = f.name) }) { tapTrack(ts, k, f.name) }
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
                Column { T(t.title, size = 17.sp, bold = true, lines = 2); T(t.artist, Modifier.clickable { openArtist(t); close() }, color = p.b, size = 13.sp) }
            }
            RowItem(Icons.Rounded.PlayArrow, S("m.play"), tint = p.a) { Player.play(m.all.ifEmpty { listOf(t) }, m.index, m.name); close() }
            val liked = lib.playlists.first().tracks.any { it.key == t.key }
            RowItem(Icons.Rounded.Favorite, S(if (liked) "m.unlike" else "m.like"), tint = p.play) { Store.toggleLike(t); close() }
            RowItem(Icons.AutoMirrored.Rounded.PlaylistAdd, S("m.add")) { addTo = true }
            if (t.artist.isNotBlank() || t.artistId.isNotBlank()) RowItem(Icons.Rounded.Person, S("m.artist"), t.artist) { openArtist(t); close() }
            if (m.list > 0) RowItem(Icons.Rounded.Delete, S("m.remove")) { Store.editList(m.list) { pl -> pl.copy(tracks = pl.tracks.filter { it.key != t.key }) }; close() }
            if (!t.isLocal) {
                RowItem(Icons.Rounded.Waves, S("m.wave")) { Player.toggleWave(t); if (!Player.state.value.wave) Player.toggleWave(t); close() }
                val job = jobs[t.key]
                val saved = remember(t.key) { Local.isSaved(t) }
                if (saved) RowItem(Icons.Rounded.Download, S("m.saved"), tint = p.play) { close() }
                else RowItem(Icons.Rounded.Download, if (job != null) S("m.downloading", (job * 100).toInt()) else S("m.download"), tint = p.play) {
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
