package com.mrsnowman.blankcloud.net

import com.mrsnowman.blankcloud.data.JSON
import com.mrsnowman.blankcloud.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * YouTube Music through the API its own site uses — the same calls as the desktop player:
 * search with artists / albums / playlists on top, artist pages, albums and playlists.
 * Section rows carry a string key ("sec.songs") as their title; the interface translates it.
 */
object Ytm {
    private val filters = mapOf(
        "songs" to "EgWKAQIIAWoMEA4QChADEAQQCRAF", "albums" to "EgWKAQIYAWoMEA4QChADEAQQCRAF",
        "artists" to "EgWKAQIgAWoMEA4QChADEAQQCRAF", "playlists" to "EgeKAQQoAEABagwQDhAKEAMQBBAJEAU=",
    )
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"
    private val json = "application/json".toMediaType()

    class Page(val title: String, val artist: String, val cover: String, val info: String, val rows: List<Track>, val artistId: String = "", val more: Boolean = false)

    private fun call(endpoint: String, args: JsonObjectBuilder.() -> Unit): JsonElement {
        val body = buildJsonObject {
            args()
            putJsonObject("context") { putJsonObject("client") { put("clientName", "WEB_REMIX"); put("clientVersion", "1.20241127.01.00"); put("hl", "en"); put("gl", "US") } }
        }
        val rq = Request.Builder().url("https://music.youtube.com/youtubei/v1/$endpoint${if ('?' in endpoint) "&" else "?"}prettyPrint=false")
            .post(body.toString().toRequestBody(json)).header("User-Agent", UA).header("Origin", "https://music.youtube.com").build()
        Sources.http.newCall(rq).execute().use { r ->
            if (!r.isSuccessful) throw java.io.IOException("YouTube Music HTTP ${r.code}")
            return JSON.parseToJsonElement(r.body!!.string())
        }
    }

    private fun walk(e: JsonElement?, fn: (JsonObject) -> Unit) {
        when (e) {
            is JsonObject -> { fn(e); e.values.forEach { walk(it, fn) } }
            is JsonArray -> e.forEach { walk(it, fn) }
            else -> {}
        }
    }

    private fun JsonElement?.dig(vararg keys: String): JsonElement? {
        var v = this
        for (k in keys) v = (v as? JsonObject)?.get(k) ?: return null
        return v
    }

    private fun JsonElement?.str(): String = (this as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
    private fun JsonElement?.arr(): List<JsonElement> = (this as? JsonArray) ?: emptyList()
    private fun runs(e: JsonElement?): String = e.dig("runs").arr().joinToString("") { it.dig("text").str() }.trim()
    private fun lastThumb(e: JsonElement?): String = e.dig("thumbnails").arr().lastOrNull().dig("url").str()

    private class Item(val title: String, val sub: List<String>, val videoId: String, val browseId: String, val thumb: String, val artistId: String, val dur: String)
    private class Card(val title: String, val sub: String, val id: String, val thumb: String)

    private fun items(root: JsonElement?): List<Item> {
        val out = ArrayList<Item>()
        walk(root) { m ->
            val r = m["musicResponsiveListItemRenderer"] as? JsonObject ?: return@walk
            val cols = r["flexColumns"].arr()
            fun col(i: Int) = cols.getOrNull(i).dig("musicResponsiveListItemFlexColumnRenderer", "text")
            val title = runs(col(0))
            if (title.isEmpty()) return@walk
            val artistId = col(1).dig("runs").arr().firstNotNullOfOrNull { run -> run.dig("navigationEndpoint", "browseEndpoint", "browseId").str().takeIf { it.startsWith("UC") } }.orEmpty()
            val dur = r["fixedColumns"].arr().firstOrNull().dig("musicResponsiveListItemFixedColumnRenderer", "text").let(::runs)
            out += Item(title, runs(col(1)).split("•").map { it.trim() }.filter { it.isNotEmpty() }, r.dig("playlistItemData", "videoId").str(),
                r.dig("navigationEndpoint", "browseEndpoint", "browseId").str(), lastThumb(r.dig("thumbnail", "musicThumbnailRenderer", "thumbnail")), artistId, dur)
        }
        return out
    }

    private fun cards(root: JsonElement?): List<Card> {
        val out = ArrayList<Card>()
        walk(root) { m ->
            val r = m["musicTwoRowItemRenderer"] as? JsonObject ?: return@walk
            val c = Card(runs(r["title"]), runs(r["subtitle"]), r.dig("navigationEndpoint", "browseEndpoint", "browseId").str(),
                lastThumb(r.dig("thumbnailRenderer", "musicThumbnailRenderer", "thumbnail")))
            if (c.title.isNotEmpty() && c.id.isNotEmpty()) out += c
        }
        return out
    }

    private val sizeRe = Regex("=w\\d+-h\\d+")
    private fun thumb(u: String) = sizeRe.replace(u, "=w400-h400")
    private fun ytThumb(id: String) = "https://i.ytimg.com/vi/$id/hqdefault.jpg"

    private fun clock(s: String): Int {
        val p = s.split(":")
        if (p.size !in 2..3) return 0
        var n = 0
        for (x in p) n = n * 60 + (x.trim().toIntOrNull() ?: return 0)
        return n
    }

    private fun artistRow(name: String, id: String, th: String, info: String = "") = Track(kind = "artist", title = name, url = id, source = "yt", cover = thumb(th), info = info)
    private fun albumRow(title: String, id: String, th: String, artist: String, info: String = "") =
        Track(kind = "album", title = title, artist = artist, url = "https://music.youtube.com/browse/$id", source = "yt", cover = thumb(th), info = info)
    private fun playlistRow(title: String, id: String, th: String, artist: String = "") =
        Track(kind = "playlist", title = title, artist = artist, url = "https://music.youtube.com/playlist?list=" + id.removePrefix("VL"), source = "yt", cover = thumb(th))
    private fun head(key: String) = Track(kind = "head", title = key)

    private fun songs(list: List<Item>): List<Track> = list.filter { it.videoId.isNotEmpty() }.map {
        Track(title = it.title, artist = it.sub.firstOrNull().orEmpty(), source = "yt", url = "https://www.youtube.com/watch?v=" + it.videoId,
            cover = thumb(it.thumb).ifEmpty { ytThumb(it.videoId) }, artistId = it.artistId,
            duration = clock(it.dur).takeIf { d -> d > 0 } ?: clock(it.sub.lastOrNull().orEmpty()))
    }

    private fun raw(q: String, filter: String): List<Item> = items(call("search") { put("query", q); put("params", filters.getValue(filter)) })

    /** One kind of results: songs | albums | playlists | artists. */
    suspend fun search(q: String, kind: String): List<Track> = withContext(Dispatchers.IO) {
        val list = raw(q, kind)
        when (kind) {
            "albums" -> list.filter { it.browseId.isNotEmpty() }.map { albumRow(it.title, it.browseId, it.thumb, it.sub.getOrNull(1).orEmpty(), if (it.sub.size > 2) it.sub.last() else "") }
            "artists" -> list.filter { it.browseId.startsWith("UC") }.map { artistRow(it.title, it.browseId, it.thumb, it.sub.lastOrNull().orEmpty()) }
            "playlists" -> list.filter { it.browseId.isNotEmpty() }.map { playlistRow(it.title, it.browseId, it.thumb, it.sub.firstOrNull().orEmpty()) }
            else -> songs(list)
        }
    }

    /** Like the desktop: artists (2), albums (3) and playlists (3) on top, then the songs. */
    suspend fun searchAll(q: String): List<Track> = coroutineScope {
        val so = async(Dispatchers.IO) { search(q, "songs") }
        val ar = async(Dispatchers.IO) { runCatching { search(q, "artists") }.getOrDefault(emptyList()) }
        val al = async(Dispatchers.IO) { runCatching { search(q, "albums") }.getOrDefault(emptyList()) }
        val pl = async(Dispatchers.IO) { runCatching { search(q, "playlists") }.getOrDefault(emptyList()) }
        ar.await().take(2) + al.await().take(3) + pl.await().take(3) + so.await()
    }

    private fun releaseInfo(sub: String) = sub.split("•").map { it.trim() }.filter { it.isNotEmpty() && it != "Album" && it != "Single" }.joinToString(" · ")

    private class Shelf(val title: String, val songs: List<Item>, var cards: List<Card>, val moreId: String, val moreParams: String)

    suspend fun artist(id: String): Page = coroutineScope {
        val root = withContext(Dispatchers.IO) { call("browse") { put("browseId", id) } }
        var name = ""
        var banner = ""
        var info = ""
        for (hk in listOf("musicImmersiveHeaderRenderer", "musicVisualHeaderRenderer")) {
            val h = root.dig("header", hk)
            if (name.isEmpty()) name = runs(h.dig("title"))
            if (banner.isEmpty()) banner = lastThumb(h.dig("thumbnail", "musicThumbnailRenderer", "thumbnail"))
            if (info.isEmpty()) info = runs(h.dig("subscriptionButton", "subscribeButtonRenderer", "subscriberCountText"))
        }
        val shelves = ArrayList<Shelf>()
        walk(root) { m ->
            (m["musicShelfRenderer"] as? JsonObject)?.let { r ->
                shelves += Shelf(runs(r["title"]), items(r["contents"]), emptyList(),
                    r.dig("title", "runs").arr().firstOrNull().dig("navigationEndpoint", "browseEndpoint", "browseId").str(), "")
            }
            (m["musicCarouselShelfRenderer"] as? JsonObject)?.let { r ->
                val h = r.dig("header", "musicCarouselShelfBasicHeaderRenderer")
                val be = h.dig("moreContentButton", "buttonRenderer", "navigationEndpoint", "browseEndpoint")
                shelves += Shelf(runs(h.dig("title")), emptyList(), cards(r["contents"]), be.dig("browseId").str(), be.dig("params").str())
            }
        }
        if (shelves.isEmpty()) throw IllegalStateException("artist not found")
        // the page has a wide banner only: the square picture comes from the artist search;
        // the carousels hold ~10 releases, the discography grid has them all
        val avatar = async(Dispatchers.IO) { runCatching { raw(name, "artists").firstOrNull { it.browseId == id }?.thumb.orEmpty() }.getOrDefault("") }
        val full = shelves.filter { s -> s.title.lowercase().let { it == "albums" || it.startsWith("singles") } && s.moreId.startsWith("MPAD") }.map { s ->
            async(Dispatchers.IO) { runCatching { cards(call("browse") { put("browseId", s.moreId); put("params", s.moreParams) }) }.getOrNull()?.let { if (it.size > s.cards.size) s.cards = it } }
        }
        full.forEach { it.await() }
        val sec = LinkedHashMap<String, MutableList<Track>>()
        for (k in listOf("songs", "albums", "singles", "playlists", "featured", "similar")) sec[k] = ArrayList()
        for (s in shelves) {
            val low = s.title.lowercase()
            when {
                low == "top songs" || low == "songs" -> {
                    sec.getValue("songs") += songs(s.songs).map { if (it.artist.isEmpty()) it.copy(artist = name) else it }
                    if (s.moreId.startsWith("VL")) sec.getValue("songs") += playlistRow("sec.allSongs", s.moreId, "", name)
                }
                low == "albums" || low.startsWith("singles") ->
                    sec.getValue(if (low == "albums") "albums" else "singles") += s.cards.map { albumRow(it.title, it.id, it.thumb, name, releaseInfo(it.sub)) }
                low.startsWith("playlists") || low.startsWith("featured on") ->
                    sec.getValue(if (low.startsWith("featured")) "featured" else "playlists") += s.cards.filter { it.id.startsWith("VL") }
                        .map { playlistRow(it.title, it.id, it.thumb, it.sub.split("•").getOrNull(1)?.trim().orEmpty()) }
                low.startsWith("fans might") || low.startsWith("similar") ->
                    sec.getValue("similar") += s.cards.filter { it.id.startsWith("UC") }.map { artistRow(it.title, it.id, it.thumb) }
            }
        }
        val rows = sec.filterValues { it.isNotEmpty() }.flatMap { (k, v) -> listOf(head("sec.$k")) + v }
        if (rows.isEmpty()) throw IllegalStateException("artist not found")
        Page(name, "", avatar.await().let(::thumb).ifEmpty { banner }, info, rows, artistId = id)
    }

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** "Noize MC, Монеточка & X feat. Y" → "Noize MC" */
    fun mainArtist(name: String): String {
        val low = name.lowercase()
        val cut = listOf(",", " & ", " feat", " ft.", " x ", " и ", " and ").map { low.indexOf(it) }.filter { it > 0 }.minOrNull() ?: name.length
        return name.take(cut).trim()
    }

    suspend fun findArtist(name: String): String = withContext(Dispatchers.IO) {
        val list = raw(mainArtist(name), "artists").filter { it.browseId.startsWith("UC") }
        (list.firstOrNull { norm(it.title) == norm(mainArtist(name)) } ?: list.firstOrNull())?.browseId ?: throw IllegalStateException("artist not found")
    }

    private val listRe = Regex("[?&]list=([A-Za-z0-9_-]+)")
    private fun browseId(url: String): String = if ("/browse/" in url) url.substringAfter("/browse/") else listRe.find(url)?.let { "VL" + it.groupValues[1] }.orEmpty()

    /** An album or a playlist row as a page with its tracks. */
    suspend fun list(row: Track): Page = withContext(Dispatchers.IO) {
        val id = browseId(row.url)
        if (id.isEmpty()) throw IllegalStateException("not a list")
        val root = call("browse") { put("browseId", id) }
        var cover = ""
        var artist = row.artist
        var artistId = ""
        var info = ""
        var title = ""
        var more = false
        walk(root) { m ->
            (m["musicResponsiveHeaderRenderer"] as? JsonObject)?.let { r ->
                if (cover.isEmpty()) {
                    cover = lastThumb(r.dig("thumbnail", "musicThumbnailRenderer", "thumbnail"))
                    title = runs(r["title"])
                    if (artist.isEmpty()) artist = runs(r["straplineTextOne"])
                    artistId = r.dig("straplineTextOne", "runs").arr().firstNotNullOfOrNull { run -> run.dig("navigationEndpoint", "browseEndpoint", "browseId").str().takeIf { it.startsWith("UC") } }.orEmpty()
                    info = listOf("subtitle", "secondSubtitle").flatMap { k -> runs(r[k]).split("•") }.map { it.trim() }.filter { it.isNotEmpty() && it != "Album" && it != "Playlist" }.joinToString(" · ")
                }
            }
            if ("continuationItemRenderer" in m || "nextContinuationData" in m) more = true
        }
        cover = thumb(cover)
        val album = row.kind == "album"
        val tracks = items(root).filter { it.videoId.isNotEmpty() }.map {
            Track(title = it.title, source = "yt", url = "https://www.youtube.com/watch?v=" + it.videoId, artistId = it.artistId.ifEmpty { if (album) artistId else "" }, duration = clock(it.dur),
                artist = it.sub.firstOrNull().orEmpty().ifEmpty { artist },
                cover = when { album && row.cover.isNotEmpty() -> row.cover; album && cover.isNotEmpty() -> cover; it.thumb.isNotEmpty() -> thumb(it.thumb); else -> ytThumb(it.videoId) })
        }
        Page(title.ifEmpty { row.title }, artist, cover.ifEmpty { row.cover }, info, tracks, artistId, more)
    }
}
