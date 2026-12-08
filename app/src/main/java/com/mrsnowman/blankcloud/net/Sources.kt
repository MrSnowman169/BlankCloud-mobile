package com.mrsnowman.blankcloud.net

import com.mrsnowman.blankcloud.data.Playlist
import com.mrsnowman.blankcloud.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Online sources: what yt-dlp and the YouTube Music API do for the desktop player is done
 * here by NewPipeExtractor — search, stream links, "similar tracks" radio, playlists by link.
 */
object Sources {
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()

    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"

    private object Dl : Downloader() {
        override fun execute(request: Request): Response {
            val body = request.dataToSend()?.toRequestBody(null)
            val b = okhttp3.Request.Builder().url(request.url()).method(request.httpMethod(), body)
                .header("User-Agent", UA)
            request.headers().forEach { (k, vs) ->
                b.removeHeader(k)
                vs.forEach { b.addHeader(k, it) }
            }
            http.newCall(b.build()).execute().use { r ->
                if (r.code == 429) throw org.schabi.newpipe.extractor.exceptions.ReCaptchaException("rate limited", request.url())
                return Response(r.code, r.message, r.headers.toMultimap(), r.body?.string(), r.request.url.toString())
            }
        }
    }

    @Volatile private var ready = false
    private fun init() {
        if (ready) return
        synchronized(this) {
            if (!ready) {
                NewPipe.init(Dl, Localization("en", "US"))
                ready = true
            }
        }
    }

    suspend fun <T> withIo(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    data class Stream(val url: String, val ext: String, val bitrate: Int, val hls: Boolean = false, val at: Long = System.currentTimeMillis())

    private val streams = ConcurrentHashMap<String, Stream>()

    private fun item(i: StreamInfoItem, src: String) = Track(
        title = i.name.orEmpty(),
        artist = i.uploaderName.orEmpty().removeSuffix(" - Topic"),
        duration = i.duration.toInt().coerceAtLeast(0),
        url = i.url.orEmpty(),
        cover = i.thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
        source = src,
        // the uploader's page: a UC… id on YouTube (the artist page), a link on SoundCloud
        artistId = i.uploaderUrl.orEmpty().let { u -> chanRe.find(u)?.groupValues?.get(1) ?: if (src == "sc") u else "" },
    )

    private val chanRe = Regex("/channel/(UC[A-Za-z0-9_-]+)")

    private fun pic(l: List<org.schabi.newpipe.extractor.Image>) = l.maxByOrNull { it.width }?.url.orEmpty()

    /** Any search or page row: a track, a playlist / album, a channel (artist). */
    private fun row(i: org.schabi.newpipe.extractor.InfoItem, src: String): Track? = when (i) {
        is StreamInfoItem -> item(i, src)
        is org.schabi.newpipe.extractor.playlist.PlaylistInfoItem -> Track(title = i.name.orEmpty(), artist = i.uploaderName.orEmpty(), url = i.url.orEmpty(), cover = pic(i.thumbnails),
            source = src, kind = "playlist", info = if (i.streamCount > 0) i.streamCount.toString() + " ♪" else "")
        is org.schabi.newpipe.extractor.channel.ChannelInfoItem -> Track(title = i.name.orEmpty().removeSuffix(" - Topic"), url = i.url.orEmpty(), cover = pic(i.thumbnails), source = src, kind = "artist")
        else -> null
    }

    /** kind: tracks | playlists | artists — for plain YouTube and SoundCloud (YouTube Music has its own search). */
    suspend fun searchKind(src: String, q: String, kind: String): List<Track> = withContext(Dispatchers.IO) {
        if (kind == "tracks") return@withContext search(src, q)
        init()
        val sc = src == "sc"
        val svc = if (sc) ServiceList.SoundCloud else ServiceList.YouTube
        val filter = when (kind) {
            "playlists" -> if (sc) "playlists" else YoutubeSearchQueryHandlerFactory.PLAYLISTS
            else -> if (sc) "users" else YoutubeSearchQueryHandlerFactory.CHANNELS
        }
        val ex = svc.getSearchExtractor(q, listOf(filter), "")
        ex.fetchPage()
        ex.initialPage.items.mapNotNull { row(it, if (sc) "sc" else "yt") }.filter { it.url.isNotEmpty() }
    }

    /** A channel / SoundCloud user as an artist page: its tracks, albums and playlists under section rows. */
    suspend fun channel(url: String): Ytm.Page = withContext(Dispatchers.IO) {
        init()
        val svc = NewPipe.getServiceByUrl(url)
        val tag = if (svc == ServiceList.SoundCloud) "sc" else "yt"
        val info = org.schabi.newpipe.extractor.channel.ChannelInfo.getInfo(svc, url)
        val rows = ArrayList<Track>()
        for (tab in info.tabs) {
            val name = tab.contentFilters.firstOrNull() ?: continue
            if (name !in setOf("tracks", "videos", "albums", "playlists")) continue
            val list = runCatching { org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo.getInfo(svc, tab).relatedItems.mapNotNull { row(it, tag) } }.getOrDefault(emptyList())
                .filter { it.url.isNotEmpty() }.take(80).map { if (it.artist.isEmpty() && it.kind != "artist") it.copy(artist = info.name.orEmpty()) else it }
            if (list.isNotEmpty()) { rows += Track(kind = "head", title = "sec." + (if (name == "videos" || name == "tracks") "songs" else name)); rows += list }
        }
        if (rows.isEmpty()) throw IllegalStateException("empty page")
        Ytm.Page(info.name.orEmpty().removeSuffix(" - Topic"), "", pic(info.avatars), if (info.subscriberCount > 0) "%,d".format(info.subscriberCount) else "", rows)
    }

    private fun byQuality(l: List<org.schabi.newpipe.extractor.stream.AudioStream>, forFile: Boolean): org.schabi.newpipe.extractor.stream.AudioStream? = when (if (forFile) "high" else com.mrsnowman.blankcloud.data.Store.s.quality) {
        "low" -> l.minByOrNull { if (it.averageBitrate > 0) it.averageBitrate else Int.MAX_VALUE }
        "medium" -> l.filter { it.averageBitrate in 1..165 }.maxByOrNull { it.averageBitrate } ?: l.minByOrNull { if (it.averageBitrate > 0) it.averageBitrate else Int.MAX_VALUE }
        else -> l.maxByOrNull { it.averageBitrate }
    }

    /** src: ytm (songs of YouTube Music) | yt | sc */
    suspend fun search(src: String, q: String): List<Track> = withContext(Dispatchers.IO) {
        init()
        val (svc, filter, tag) = when (src) {
            "sc" -> Triple(ServiceList.SoundCloud, listOf("tracks"), "sc")
            "yt" -> Triple(ServiceList.YouTube, listOf(YoutubeSearchQueryHandlerFactory.VIDEOS), "yt")
            else -> Triple(ServiceList.YouTube, listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS), "yt")
        }
        val ex = svc.getSearchExtractor(q, filter, "")
        ex.fetchPage()
        val out = ArrayList<Track>()
        var page = ex.initialPage
        out += page.items.filterIsInstance<StreamInfoItem>().map { item(it, tag) }
        if (out.size < 30 && page.hasNextPage()) runCatching {
            page = ex.getPage(page.nextPage)
            out += page.items.filterIsInstance<StreamInfoItem>().map { item(it, tag) }
        }
        out.filter { it.url.isNotEmpty() }.distinctBy { it.url }
    }

    /** The page url of a track: its own, or the first YouTube Music hit for an imported (Spotify) track. */
    suspend fun pageUrl(t: Track): String {
        if (t.url.startsWith("http")) return t.url
        val q = t.query.ifBlank { "${t.artist} ${t.title}" }
        return search("ytm", q).firstOrNull()?.url ?: search("yt", q).firstOrNull()?.url
            ?: throw IllegalStateException("not found: $q")
    }

    /** Direct audio link of the best quality. Cached for a while: the links live a few hours. */
    suspend fun stream(t: Track, fresh: Boolean = false, hls: Boolean = false, forFile: Boolean = false): Stream = withContext(Dispatchers.IO) {
        val ck = t.key + (if (hls) "|hls" else "") + (if (forFile) "|file" else "|" + com.mrsnowman.blankcloud.data.Store.s.quality)
        if (!fresh) streams[ck]?.let { if (System.currentTimeMillis() - it.at < 90 * 60_000) return@withContext it }
        init()
        val info = StreamInfo.getInfo(pageUrl(t))
        val audio = info.audioStreams.filter { it.isUrl }
        val prog = audio.filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
        val segs = audio.filter { it.deliveryMethod == DeliveryMethod.HLS }
        // the player asks for the kind its media source was built for (SoundCloud = HLS);
        // a file wants one piece, or MP3 segments that can simply be joined
        val best = when {
            forFile -> prog.maxByOrNull { it.averageBitrate } ?: segs.filter { it.format?.suffix == "mp3" }.maxByOrNull { it.averageBitrate } ?: segs.maxByOrNull { it.averageBitrate }
            hls -> byQuality(segs, false) ?: byQuality(prog, false)
            else -> byQuality(prog, false) ?: byQuality(segs, false)
        } ?: audio.maxByOrNull { it.averageBitrate }
        val s = if (best != null) Stream(best.content, best.format?.suffix ?: "m4a", best.averageBitrate, best.deliveryMethod == DeliveryMethod.HLS)
        else {
            // some live or odd items only have a manifest or muxed video
            val hlsUrl = info.hlsUrl.orEmpty()
            val v = info.videoStreams.filter { it.isUrl }.minByOrNull { it.bitrate }
            when {
                hlsUrl.isNotEmpty() -> Stream(hlsUrl, "m3u8", 0, true)
                v != null -> Stream(v.content, v.format?.suffix ?: "mp4", 0)
                else -> throw IllegalStateException("no audio stream")
            }
        }
        streams[ck] = s
        s
    }

    private val ytIdRe = Regex("(?:v=|youtu\\.be/|/shorts/)([A-Za-z0-9_-]{11})")
    fun ytId(u: String): String = ytIdRe.find(u)?.groupValues?.get(1).orEmpty()

    /** The wave: tracks similar to the seed (YouTube's own radio mix). */
    suspend fun radio(seed: Track): List<Track> = withContext(Dispatchers.IO) {
        init()
        var id = ytId(seed.url)
        if (id.isEmpty()) id = ytId(search("ytm", seed.query.ifBlank { "${seed.artist} ${seed.title}" }).firstOrNull()?.url.orEmpty())
        if (id.isEmpty()) return@withContext emptyList()
        val info = PlaylistInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$id&list=RD$id")
        info.relatedItems.filterIsInstance<StreamInfoItem>().map { item(it, "yt") }.filter { ytId(it.url) != id }
    }

    /** A YouTube / SoundCloud playlist, album or channel by link. */
    suspend fun import(link: String, progress: (Int) -> Unit = {}): Playlist = withContext(Dispatchers.IO) {
        init()
        val svc = NewPipe.getServiceByUrl(link)
        val tag = if (svc == ServiceList.SoundCloud) "sc" else "yt"
        val info = PlaylistInfo.getInfo(svc, link)
        val out = ArrayList<Track>()
        out += info.relatedItems.filterIsInstance<StreamInfoItem>().map { item(it, tag) }
        var next = info.nextPage
        while (next != null && out.size < 2000) {
            progress(out.size)
            val more = PlaylistInfo.getMoreItems(svc, link, next)
            out += more.items.filterIsInstance<StreamInfoItem>().map { item(it, tag) }
            next = more.nextPage
        }
        Playlist(name = info.name.orEmpty().ifBlank { "Playlist" }, origin = link, tracks = out)
    }

    // ---------- lyrics (LRCLIB, like the desktop) ----------

    data class Line(val at: Double, val text: String)
    data class Lyrics(val lines: List<Line>, val synced: Boolean)

    private val junk = Regex("(?i)\\s*[\\(\\[](feat|ft\\.|prod|official|lyric|audio|video|remaster|explicit)[^\\)\\]]*[\\)\\]]")
    private val lrc = Regex("^\\[(\\d+):(\\d+(?:\\.\\d+)?)]\\s*(.*)$")

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun getJson(u: String): kotlinx.serialization.json.JsonElement? = try {
        http.newCall(okhttp3.Request.Builder().url(u).header("User-Agent", "BlankCloud (https://github.com/MrSnowman169/BlankCloud)").build())
            .execute().use { r -> if (r.isSuccessful) com.mrsnowman.blankcloud.data.JSON.parseToJsonElement(r.body!!.string()) else null }
    } catch (e: Exception) { null }

    private fun JsonObject.str(k: String) = (this[k] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()

    fun parseLrc(s: String): Lyrics = Lyrics(s.lines().mapNotNull { l ->
        lrc.find(l.trim())?.let { m ->
            val text = m.groupValues[3].trim()
            if (text.isEmpty()) null else Line(m.groupValues[1].toInt() * 60 + m.groupValues[2].toDouble(), text)
        }
    }, true)

    private fun plain(s: String) = Lyrics(s.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { Line(-1.0, it) }, false)

    suspend fun lyrics(t: Track, dur: Double): Lyrics? = withContext(Dispatchers.IO) {
        val title = junk.replace(t.title, "").trim()
        val artist = t.artist.split(",", " feat", " ft.", " & ", " x ").first().trim()
        var syn = ""
        var pl = ""
        val q = "artist_name=${enc(artist)}&track_name=${enc(title)}"
        (getJson("https://lrclib.net/api/get?$q" + if (dur > 0) "&duration=${(dur + 0.5).toInt()}" else "") as? JsonObject)?.let {
            syn = it.str("syncedLyrics"); pl = it.str("plainLyrics")
        }
        // some records hold a single line: such a stub does not stop the search for a full text
        fun full(s0: String, p0: String) = s0.lines().size >= 4 || p0.lines().size >= 4
        if (!full(syn, pl)) {
            var score = Double.MAX_VALUE
            (getJson("https://lrclib.net/api/search?$q") as? JsonArray)?.forEach { e ->
                val o = e.jsonObject
                val s0 = o.str("syncedLyrics"); val p0 = o.str("plainLyrics")
                if (!full(s0, p0)) return@forEach
                var sc = if (dur > 0) kotlin.math.abs((o["duration"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0) - dur) else 0.0
                if (s0.isEmpty()) sc += 30
                if (sc < score) { score = sc; syn = s0; pl = p0 }
            }
        }
        when {
            syn.isNotEmpty() -> parseLrc(syn).takeIf { it.lines.isNotEmpty() } ?: plain(pl).takeIf { it.lines.isNotEmpty() }
            pl.isNotEmpty() -> plain(pl)
            else -> null
        }
    }
}
