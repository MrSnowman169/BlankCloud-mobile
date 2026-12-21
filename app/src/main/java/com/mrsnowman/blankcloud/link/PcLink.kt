package com.mrsnowman.blankcloud.link

import android.content.Context
import android.os.Build
import com.mrsnowman.blankcloud.data.Device
import com.mrsnowman.blankcloud.data.JSON
import com.mrsnowman.blankcloud.data.Playlist
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.data.Track
import com.mrsnowman.blankcloud.net.Sources
import com.mrsnowman.blankcloud.player.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.TimeUnit

@Serializable
data class PcTheme(val name: String = "", val a: String = "", val b: String = "", val c: String = "", val text: String = "",
                   val dim: String = "", val deep: String = "", val play: String = "")

@Serializable
data class PcState(
    val v: Int = 0, val name: String = "", val version: String = "", val track: Track? = null, val key: String = "",
    val playing: Boolean = false, val paused: Boolean = false, val buffering: Boolean = false,
    val pos: Double = 0.0, val dur: Double = 0.0, val at: Long = 0, val vol: Int = 0,
    val shuffle: Boolean = false, val repeat: Int = 0, val wave: Boolean = false, val liked: Boolean = false,
    val qName: String = "", val qIdx: Int = 0, val qLen: Int = 0, val qRev: Int = 0, val libRev: Int = 0,
    val theme: PcTheme = PcTheme(), val style: String = "legacy", val lang: String = "",
    val karaoke: Boolean = false, val handoff: Long = 0, val rev: Int = 0,
    val downloads: Boolean = false, val transfer: Long = 0, // the PC serves /v1/downloads; a transfer waits for this phone
) {
    @kotlinx.serialization.Transient var got: Long = System.currentTimeMillis() // when this phone received it
    /** position right now: the computer's value plus the time that passed since */
    fun posNow(): Double = if (playing && !paused && !buffering) (pos + (System.currentTimeMillis() - got) / 1000.0).coerceAtMost(if (dur > 0) dur else Double.MAX_VALUE) else pos
}

@Serializable private data class QueueReply(val rev: Int = 0, val name: String = "", val index: Int = -1, val tracks: List<Track> = emptyList())
@Serializable private data class LibReply(val rev: Int = 0, val playlists: List<Playlist> = emptyList())
@Serializable private data class SearchReply(val src: String = "", val tracks: List<Track> = emptyList(), val error: String = "")
@Serializable private data class LyrLine(val at: Double = -1.0, val text: String = "")
@Serializable private data class LyrReply(val state: String = "none", val key: String = "", val synced: Boolean = false, val lines: List<LyrLine> = emptyList())
@Serializable private data class Handoff(val id: Long = 0, val tracks: List<Track> = emptyList(), val index: Int = 0, val pos: Double = 0.0,
                                         val name: String = "", val wave: Boolean = false, val shuffle: Boolean = false, val repeat: Int = 0)
@Serializable private data class PairReply(val v: Int = 0, val name: String = "", val id: String = "", val version: String = "",
                                           val youtube_api_key: String = "", val soundcloud_client_id: String = "", val error: String = "")

/**
 * The link to BlankCloud on a computer: the phone is its remote control and karaoke screen,
 * takes its playlists and keys, and picks up the track the computer hands over.
 * Any number of computers can be paired; one is active at a time.
 */
object PcLink {
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val http = Sources.http.newBuilder().connectTimeout(3, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS).build()
    private val quick = Sources.http.newBuilder().connectTimeout(2, TimeUnit.SECONDS).readTimeout(6, TimeUnit.SECONDS).build()
    private val json = "application/json".toMediaType()
    // the downloads go only to the paired PC: no proxy, no redirects (the token must not travel further)
    private val files = http.newBuilder().proxy(java.net.Proxy.NO_PROXY).followRedirects(false).followSslRedirects(false).build()
    private var loop: Job? = null
    private var downloadJob: Job? = null
    private var downloadDevice = ""
    private var attemptedTransfer: Pair<String, Long>? = null
    private var host = ""

    private val _state = MutableStateFlow<PcState?>(null)
    val state: StateFlow<PcState?> = _state
    private val _online = MutableStateFlow(false)
    val online: StateFlow<Boolean> = _online
    private val _downloads = MutableStateFlow(PcDownloadStatus())
    internal val downloads: StateFlow<PcDownloadStatus> = _downloads
    private val _queue = MutableStateFlow<Pair<Int, List<Track>>>(-1 to emptyList())
    val queue: StateFlow<Pair<Int, List<Track>>> = _queue
    private val _library = MutableStateFlow<List<Playlist>>(emptyList())
    val library: StateFlow<List<Playlist>> = _library
    private val _lyrics = MutableStateFlow<Triple<String, String, Sources.Lyrics?>>(Triple("", "none", null)) // key, state, lyrics
    val lyrics: StateFlow<Triple<String, String, Sources.Lyrics?>> = _lyrics
    private val _took = MutableStateFlow(0L) // bumps when a handoff was picked up (the UI opens the player)
    val took: StateFlow<Long> = _took

    val active: Device? get() = Store.s.devices.firstOrNull { it.id == Store.s.activeDevice }

    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        start()
    }

    class LinkError(val code: String) : Exception(code)

    /** QR text: BC:<port>:<secret>:<ip>[/<ip>] */
    fun parse(code: String): Triple<Int, String, List<String>>? {
        val p = code.trim().split(":")
        if (p.size < 4 || p[0] != "BC") return null
        val port = p[1].toIntOrNull() ?: return null
        val hosts = p[3].split("/").filter { it.matches(Regex("[0-9.]{7,15}")) }
        if (p[2].length < 8 || hosts.isEmpty()) return null
        return Triple(port, p[2], hosts)
    }

    private fun req(d: Device, h: String, path: String) = Request.Builder().url("http://$h:${d.port}/v1/$path")
        .header("Authorization", "Bearer ${d.token}").header("X-Device", Store.s.deviceId)

    suspend fun pair(code: String): Device = withContext(Dispatchers.IO) {
        val (port, token, hosts) = parse(code) ?: throw LinkError("code")
        val probe = Device("", "", token, hosts, port)
        val body = buildJsonObject { put("id", Store.s.deviceId); put("name", "${Build.MANUFACTURER} ${Build.MODEL}".trim()) }.toString()
        var last: Exception = LinkError("net")
        for (h in hosts) {
            try {
                quick.newCall(req(probe, h, "pair").post(body.toRequestBody(json)).build()).execute().use { r ->
                    val rep = runCatching { JSON.decodeFromString<PairReply>(r.body!!.string()) }.getOrDefault(PairReply())
                    if (!r.isSuccessful) throw LinkError(if (r.code == 403) "closed" else "token")
                    val dev = Device(rep.id.ifBlank { token.takeLast(8) }, rep.name.ifBlank { h }, token, listOf(h) + (hosts - h), port)
                    Store.update { s ->
                        s.copy(
                            devices = s.devices.filter { it.id != dev.id } + dev, activeDevice = dev.id,
                            // the computer's keys come along, so nothing is typed twice
                            youtubeApiKey = s.youtubeApiKey.ifBlank { rep.youtube_api_key },
                            soundcloudClientId = s.soundcloudClientId.ifBlank { rep.soundcloud_client_id },
                        )
                    }
                    start()
                    return@withContext dev
                }
            } catch (e: LinkError) { throw e } catch (e: Exception) { last = LinkError("net") }
        }
        throw last
    }

    fun forget(id: String) {
        Store.update { s -> s.copy(devices = s.devices.filter { it.id != id }, activeDevice = if (s.activeDevice == id) s.devices.firstOrNull { it.id != id }?.id.orEmpty() else s.activeDevice) }
        start()
    }

    fun activate(id: String) { Store.update { it.copy(activeDevice = id) }; start() }

    /** (Re)starts the connection to the active computer. */
    fun start() {
        loop?.cancel()
        if (active?.id != downloadDevice) {
            downloadJob?.cancel()
            _downloads.value = PcDownloadStatus()
        }
        _state.value = null; _online.value = false; _queue.value = -1 to emptyList(); _library.value = emptyList()
        val d = active ?: return
        host = d.hosts.firstOrNull().orEmpty()
        loop = scope.launch {
            var rev = -1
            var qRev = -1
            var libRev = -1
            var fails = 0
            while (isActive) {
                val dev = active ?: return@launch
                try {
                    val st = http.newCall(req(dev, host, "state?rev=$rev&wait=25").build()).execute().use { r ->
                        if (r.code == 401) throw LinkError("unpaired")
                        if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
                        JSON.decodeFromString<PcState>(r.body!!.string())
                    }
                    fails = 0
                    rev = st.rev
                    _state.value = st
                    _online.value = true
                    if (st.qRev != qRev || st.qIdx != _queue.value.first) {
                        runCatching { get<QueueReply>(dev, "queue") }.getOrNull()?.let { _queue.value = it.index to it.tracks; qRev = st.qRev }
                    }
                    if (st.libRev != libRev) runCatching { get<LibReply>(dev, "library") }.getOrNull()?.let { _library.value = it.playlists; libRev = st.libRev }
                    if (st.handoff != 0L && st.handoff != Store.s.lastHandoff) takeHandoff(dev)
                    if (st.downloads && st.transfer > 0L) startDownloads(dev, host, st.transfer)
                } catch (e: LinkError) {
                    _online.value = false
                    delay(15_000) // unpaired on the computer: nothing to do but wait for a new pairing
                } catch (e: Exception) {
                    _online.value = false
                    fails++
                    rev = -1
                    // another address of the same computer, then ask the network where it went
                    val others = dev.hosts.filter { it != host }
                    host = if (fails % 3 == 0) discover(dev) ?: host else others.getOrNull((fails - 1) % maxOf(1, others.size)) ?: host
                    delay(if (fails < 4) 1500L else 5000L)
                }
            }
        }
        // a track may be waiting on one of the other computers too
        scope.launch {
            Store.s.devices.filter { it.id != d.id }.forEach { o -> runCatching { takeHandoff(o, o.hosts.first()) } }
        }
    }

    private fun discover(d: Device): String? = runCatching {
        DatagramSocket().use { s ->
            s.broadcast = true
            s.soTimeout = 1500
            val q = "BLANKCLOUD?".toByteArray()
            s.send(DatagramPacket(q, q.size, InetAddress.getByName("255.255.255.255"), 47823))
            val buf = ByteArray(128)
            val end = System.currentTimeMillis() + 1500
            while (System.currentTimeMillis() < end) {
                val p = DatagramPacket(buf, buf.size)
                s.receive(p)
                val parts = String(p.data, 0, p.length).split(" ")
                if (parts.size >= 3 && parts[0] == "BLANKCLOUD!" && parts[2] == d.id) {
                    val h = p.address.hostAddress ?: continue
                    Store.update { st -> st.copy(devices = st.devices.map { if (it.id == d.id) it.copy(hosts = listOf(h) + (it.hosts - h), port = parts[1].toIntOrNull() ?: it.port) else it }) }
                    return@use h
                }
            }
            null
        }
    }.getOrNull()

    private inline fun <reified T> get(d: Device, path: String, h: String = host): T =
        quick.newBuilder().readTimeout(25, TimeUnit.SECONDS).build().newCall(req(d, h, path).build()).execute().use { r ->
            if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
            JSON.decodeFromString<T>(r.body!!.string())
        }

    private suspend fun takeHandoff(d: Device, h: String = host) {
        val ho = get<Handoff>(d, "handoff", h)
        if (ho.id == 0L || ho.id == Store.s.lastHandoff || ho.tracks.isEmpty()) return
        Store.update { it.copy(lastHandoff = ho.id) }
        withContext(Dispatchers.Main) {
            Player.setModes(ho.shuffle, ho.repeat)
            Player.play(ho.tracks, ho.index, ho.name, ho.pos, wave = ho.wave)
            _took.value = ho.id
        }
        runCatching { post(d, h, buildJsonObject { put("act", "taken"); put("v", ho.id) }) }
    }

    /** "Receive new downloads": asks the PC for its downloads catalog and takes what this phone lacks. */
    fun receiveNewDownloads() {
        val device = active ?: return
        if (!_online.value || _state.value?.downloads != true) return
        startDownloads(device, host, 0)
    }

    @Synchronized
    private fun startDownloads(device: Device, address: String, transfer: Long) {
        // a transfer the PC announced is tried once; a failed one waits for the button
        if (downloadJob?.isActive == true || (transfer != 0L && attemptedTransfer == (device.id to transfer))) return
        if (transfer > 0) attemptedTransfer = device.id to transfer
        downloadDevice = device.id
        _downloads.value = PcDownloadStatus(running = true)
        downloadJob = scope.launch {
            try {
                val report = receiveDownloads(device,
                    request = { path -> files.newCall(req(device, address, path).build()).execute() },
                    acknowledge = { id ->
                        val payload = buildJsonObject { put("id", id) }.toString().toRequestBody(json)
                        files.newCall(req(device, address, "downloads/received").post(payload).build()).execute().use {
                            if (!it.isSuccessful) throw java.io.IOException("PC receipt HTTP ${it.code}")
                        }
                    },
                    progress = { if (active?.id == device.id) _downloads.value = it },
                )
                if (active?.id == device.id) _downloads.value = report
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                if (active?.id == device.id) {
                    _downloads.value = _downloads.value.copy(running = false, completed = true, connectionError = true)
                }
            }
        }
    }

    private fun post(d: Device, h: String, body: JsonObject) {
        quick.newCall(req(d, h, "cmd").post(body.toString().toRequestBody(json)).build()).execute().close()
    }

    /** Remote-control command; the state comes back through the long poll. */
    fun cmd(act: String, v: Double = 0.0, extra: (kotlinx.serialization.json.JsonObjectBuilder.() -> Unit)? = null) {
        val d = active ?: return
        scope.launch { runCatching { post(d, host, buildJsonObject { put("act", act); put("v", v); extra?.invoke(this) }) } }
    }

    fun playOnPc(tracks: List<Track>, index: Int, name: String, pos: Double = 0.0) = cmd("tracks", pos) {
        put("i", index); put("name", name)
        put("tracks", JSON.encodeToJsonElement(tracks.filter { !it.isLocal }))
    }

    /** Sends a playlist to the computer's library (added there, or replaced when the name is taken; Liked is merged). */
    suspend fun sendList(pl: Playlist, liked: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val d = active ?: return@withContext false
        val body = buildJsonObject {
            put("act", "addlist"); put("name", pl.name); put("i", if (liked) 1 else 0)
            put("tracks", JSON.encodeToJsonElement(pl.tracks.filter { !it.isLocal && it.kind.isEmpty() }))
        }
        runCatching { quick.newBuilder().readTimeout(20, TimeUnit.SECONDS).build().newCall(req(d, host, "cmd").post(body.toString().toRequestBody(json)).build()).execute().use { it.isSuccessful } }.getOrDefault(false)
    }

    fun rename(id: String, name: String) {
        if (name.isBlank()) return
        Store.update { s -> s.copy(devices = s.devices.map { if (it.id == id) it.copy(name = name.trim().take(40)) else it }) }
    }

    /** The address the active computer is reached at right now. */
    val address: String get() = host

    suspend fun search(q: String): List<Track> = withContext(Dispatchers.IO) {
        val d = active ?: return@withContext emptyList()
        get<SearchReply>(d, "search?q=" + java.net.URLEncoder.encode(q, "UTF-8")).tracks
    }

    /** Lyrics of what the computer plays; call again while the state is "loading". */
    suspend fun fetchLyrics() = withContext(Dispatchers.IO) {
        val d = active ?: return@withContext
        runCatching { get<LyrReply>(d, "lyrics") }.getOrNull()?.let { r ->
            _lyrics.value = Triple(r.key, r.state, if (r.state == "ok") Sources.Lyrics(r.lines.map { Sources.Line(it.at, it.text) }, r.synced) else null)
        }
    }

    /** Copies the computer's playlists into the phone's library. */
    suspend fun importLibrary(): Int = withContext(Dispatchers.IO) {
        val d = active ?: return@withContext 0
        val lib = get<LibReply>(d, "library")
        withContext(Dispatchers.Main) { Store.importFromPc(lib.playlists) }
    }
}
