package com.mrsnowman.blankcloud.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID

/** Settings and playlists: two small JSON files in the app's private folder. */
object Store {
    /** origin of a playlist received from a PC with its files: blankcloud-pc:<pc id>/<list id> */
    const val PC_PLAYLIST = "blankcloud-pc:"
    private lateinit var dir: File
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()

    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings
    private val _library = MutableStateFlow(Library())
    val library: StateFlow<Library> = _library

    val s: Settings get() = _settings.value

    fun init(ctx: Context) {
        if (::dir.isInitialized) return
        dir = ctx.filesDir
        _settings.value = read("settings.json") { JSON.decodeFromString<Settings>(it) } ?: Settings()
        // a new install has nothing to compare with: no "what's new" window for it
        if (!s.setupDone && s.seenVersion.isEmpty()) update { it.copy(seenVersion = com.mrsnowman.blankcloud.BuildConfig.VERSION_NAME) }
        if (s.deviceId.isEmpty()) update { it.copy(deviceId = UUID.randomUUID().toString().replace("-", "").take(16)) }
        _library.value = (read("library.json") { JSON.decodeFromString<Library>(it) } ?: Library()).let {
            if (it.playlists.isEmpty()) Library() else it
        }
    }

    private fun <T> read(name: String, parse: (String) -> T): T? = try {
        File(dir, name).takeIf { it.exists() }?.readText()?.let(parse)
    } catch (e: Exception) { null }

    private fun write(name: String, text: String) {
        io.launch {
            lock.withLock {
                val tmp = File(dir, "$name.tmp")
                tmp.writeText(text)
                tmp.renameTo(File(dir, name))
            }
        }
    }

    fun update(f: (Settings) -> Settings) {
        val n = f(_settings.value)
        _settings.value = n
        write("settings.json", JSON.encodeToString(Settings.serializer(), n))
    }

    fun setLibrary(l: Library) {
        _library.value = l
        write("library.json", JSON.encodeToString(Library.serializer(), l))
    }

    /** Offline copies from a PC have a stable origin, independent of other playlists' names. */
    internal suspend fun receivePcPlaylists(lists: List<Playlist>): Int = kotlinx.coroutines.withContext(Dispatchers.Main) {
        if (lists.isEmpty()) return@withContext 0
        val current = _library.value.playlists.toMutableList()
        var changed = 0
        for (incoming in lists) {
            val index = current.indexOfFirst { it.origin == incoming.origin }
            if (index < 0) {
                current.add(incoming)
                changed++
            } else if (current[index].tracks != incoming.tracks) {
                current[index] = current[index].copy(tracks = incoming.tracks)
                changed++
            }
        }
        if (changed > 0) setLibrary(Library(current))
        changed
    }

    // ---- playlists
    val liked: Playlist get() = _library.value.playlists.first()
    fun isLiked(t: Track) = liked.tracks.any { it.key == t.key }

    fun toggleLike(t: Track) = editList(0) { p ->
        if (p.tracks.any { it.key == t.key }) p.copy(tracks = p.tracks.filter { it.key != t.key })
        else p.copy(tracks = listOf(t) + p.tracks)
    }

    fun editList(i: Int, f: (Playlist) -> Playlist) {
        val ps = _library.value.playlists.toMutableList()
        if (i !in ps.indices) return
        ps[i] = f(ps[i])
        setLibrary(Library(ps))
    }

    fun addList(p: Playlist) {
        val ps = _library.value.playlists
        // a list with the same name and origin is replaced: importing from the PC twice makes no copies
        val i = ps.indexOfFirst { it.name == p.name && ps.indexOf(it) > 0 && !it.origin.startsWith(PC_PLAYLIST) }
        setLibrary(Library(if (i > 0) ps.toMutableList().also { it[i] = p } else ps + p))
    }

    fun renameList(i: Int, name: String) { if (i > 0 && name.isNotBlank()) editList(i) { it.copy(name = name.trim()) } }

    fun removeList(i: Int) {
        if (i <= 0) return
        setLibrary(Library(_library.value.playlists.filterIndexed { k, _ -> k != i }))
    }

    fun addTo(i: Int, t: Track) = editList(i) { p -> if (p.tracks.any { it.key == t.key }) p else p.copy(tracks = p.tracks + t) }

    /** Playlists of the computer: Liked merges into Liked, the rest are added or replaced by name. */
    fun importFromPc(lists: List<Playlist>): Int {
        if (lists.isEmpty()) return 0
        var ps = _library.value.playlists.toMutableList()
        var n = 0
        lists.forEachIndexed { idx, p ->
            val clean = p.copy(tracks = p.tracks.filter { it.kind.isEmpty() })
            if (idx == 0) {
                val have = ps[0].tracks.map { it.key }.toSet()
                val extra = clean.tracks.filter { it.key !in have }
                ps[0] = ps[0].copy(tracks = ps[0].tracks + extra)
                n += extra.size
            } else {
                val at = ps.indexOfFirst { it.name == clean.name && !it.origin.startsWith(PC_PLAYLIST) }.takeIf { it > 0 }
                if (at != null) ps[at] = clean else ps.add(clean)
                n += clean.tracks.size
            }
        }
        setLibrary(Library(ps))
        return n
    }
}
