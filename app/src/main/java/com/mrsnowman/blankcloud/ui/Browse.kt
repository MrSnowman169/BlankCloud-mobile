package com.mrsnowman.blankcloud.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrsnowman.blankcloud.data.Playlist
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.data.Track
import com.mrsnowman.blankcloud.net.Sources
import com.mrsnowman.blankcloud.net.Ytm
import com.mrsnowman.blankcloud.player.Player

/** Opens the page of an artist, an album or a playlist row (over the tab it was opened from). */
fun openPage(row: Track) {
    if (Ui.tab > 1) Ui.tab = 1
    Ui.player = false; Ui.karaoke = false
    if (Ui.browse.lastOrNull()?.let { it.url == row.url && it.query == row.query && it.kind == row.kind } != true) Ui.browse.add(row)
}

/** The artist of a track: by the id the source gave, or by the name. */
fun openArtist(t: Track) {
    val id = t.artistId
    when {
        id.startsWith("UC") -> openPage(Track(kind = "artist", title = Ytm.mainArtist(t.artist), url = id, source = "yt"))
        id.startsWith("http") -> openPage(Track(kind = "artist", title = t.artist, url = id, source = t.source))
        t.artist.isNotBlank() -> openPage(Track(kind = "artist", title = Ytm.mainArtist(t.artist), query = t.artist, source = "yt"))
        else -> Ui.say(S("b.noArtist"))
    }
}

/** A tap on a row of any list: the playing track opens the player, another one starts, a page row opens its page. */
fun tapTrack(list: List<Track>, i: Int, name: String) {
    val t = list.getOrNull(i) ?: return
    when {
        t.kind == "head" -> {}
        t.kind.isNotEmpty() -> openPage(t)
        Player.state.value.track?.key == t.key -> Ui.player = true
        else -> Player.play(list, i, name)
    }
}

private val chanRe = Regex("/channel/(UC[A-Za-z0-9_-]+)")
private val listRe = Regex("[?&]list=([A-Za-z0-9_-]+)")

private suspend fun load(row: Track): Ytm.Page = when (row.kind) {
    "artist" -> {
        val uc = row.url.takeIf { it.startsWith("UC") } ?: chanRe.find(row.url)?.groupValues?.get(1)
        when {
            row.url.isEmpty() -> Ytm.artist(Ytm.findArtist(row.query.ifBlank { row.title }))
            uc != null -> runCatching { Ytm.artist(uc) }.getOrElse { Sources.channel("https://www.youtube.com/channel/$uc") }
            else -> Sources.channel(row.url)
        }
    }
    else -> {
        val yt = row.source == "yt" && ("music.youtube.com" in row.url || listRe.containsMatchIn(row.url))
        val pg = if (yt) runCatching { Ytm.list(row) }.getOrNull() else null
        if (pg != null && pg.rows.isNotEmpty() && !pg.more) pg
        else {
            // a long playlist (the page holds its first hundred) or another service: read it whole by the link
            val link = listRe.find(row.url)?.takeIf { yt }?.let { "https://www.youtube.com/playlist?list=" + it.groupValues[1] } ?: row.url
            val pl = runCatching { Sources.import(link) }.getOrNull()
            when {
                pl != null && pl.tracks.isNotEmpty() -> Ytm.Page(pg?.title ?: row.title.ifBlank { pl.name }, pg?.artist ?: row.artist, pg?.cover ?: row.cover, pg?.info.orEmpty(), pl.tracks, pg?.artistId.orEmpty())
                pg != null && pg.rows.isNotEmpty() -> pg
                else -> throw IllegalStateException("empty")
            }
        }
    }
}

@Composable
fun BrowseScreen(row: Track) {
    val p = pal
    val st by Player.state.collectAsState()
    var page by remember(row) { mutableStateOf<Ytm.Page?>(null) }
    var err by remember(row) { mutableStateOf("") }
    LaunchedEffect(row) { runCatching { load(row) }.onSuccess { page = it }.onFailure { err = it.message ?: S("noNet") } }
    val artist = row.kind == "artist"
    val pg = page
    val back = { Ui.browse.removeLastOrNull(); Unit }
    Column(Modifier.fillMaxSize()) {
        Header(pg?.title?.takeIf { artist } ?: if (artist) row.title else S("kind." + row.kind), onBack = back)
        if (pg == null) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                if (err.isEmpty()) CircularProgressIndicator(color = p.a) else T(S("error") + ": " + err.take(120), color = p.dim, lines = 4, align = TextAlign.Center)
            }
            return@Column
        }
        val tracks = pg.rows.filter { it.kind.isEmpty() }
        val name = if (artist) pg.title else listOf(pg.artist, pg.title).filter { it.isNotBlank() }.joinToString(" — ")
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).appear(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Thumb(pg.cover.ifEmpty { row.cover }, if (artist) 132.dp else 168.dp, round = artist)
                    Spacer(Modifier.height(12.dp))
                    T(pg.title.ifBlank { row.title }, size = 22.sp, bold = true, lines = 3, align = TextAlign.Center)
                    if (!artist && pg.artist.isNotBlank()) T(pg.artist, Modifier.clickable { openArtist(Track(artist = pg.artist, artistId = pg.artistId, source = row.source)) }.padding(4.dp), color = p.b, size = 15.sp)
                    val info = if (artist) pg.info.takeIf { it.isNotBlank() }?.let { S("b.subs", it) }.orEmpty() else listOf(Regex("\\b(19|20)\\d{2}\\b").find(pg.info)?.value.orEmpty(), listInfo(tracks)).filter { it.isNotEmpty() }.joinToString(" · ")
                    if (info.isNotEmpty()) T(info, color = p.dim, size = 12.sp, lines = 2, align = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigButton(S("m.play"), Modifier.weight(1f), primary = true, icon = Icons.Rounded.PlayArrow) { if (tracks.isNotEmpty()) { Player.play(tracks, 0, name); Ui.player = true } }
                        BigButton(S("p.shuffle"), Modifier.weight(1f), icon = Icons.Rounded.Shuffle) { if (tracks.isNotEmpty()) { Player.setModes(true, Player.state.value.repeat); Player.play(tracks, tracks.indices.random(), name) } }
                    }
                    if (!artist && tracks.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        BigButton(S("b.save"), icon = Icons.AutoMirrored.Rounded.PlaylistAdd) { Store.addList(Playlist(name = name, origin = row.url, tracks = tracks)); Ui.say(S("b.saved", name)) }
                    }
                }
            }
            itemsIndexed(pg.rows) { i, t ->
                TrackRow(t, if (t.kind.isEmpty()) tracks.indexOf(t) else -1, current = st.track?.key == t.key && t.kind.isEmpty(),
                    onMore = if (t.kind.isEmpty()) ({ Ui.menu = MenuReq(t, all = tracks, index = tracks.indexOf(t), name = name) }) else null) { tapTrack(pg.rows, i, name) }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}
