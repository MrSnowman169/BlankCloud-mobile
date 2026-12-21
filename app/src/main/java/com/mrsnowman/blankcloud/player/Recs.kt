package com.mrsnowman.blankcloud.player

import android.content.Context
import com.mrsnowman.blankcloud.data.JSON
import com.mrsnowman.blankcloud.data.PlayEntry
import com.mrsnowman.blankcloud.data.RecEngine
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.data.Track
import com.mrsnowman.blankcloud.net.Sources
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/**
 * The recommendations of the home screen, as on the desktop (2.20): what you listened to (30 s or
 * more, or to its end) goes into history.json; after every 5 listened tracks (and at start) the two
 * lists are built again in the background (data/RecEngine.kt). They are not saved with your library
 * and cannot be edited. Settings → Interface → Recommendations turns them off, and the history with them.
 */
object Recs {
    data class Lists(val similar: List<Track> = emptyList(), val fresh: List<Track> = emptyList()) {
        val empty: Boolean get() = similar.isEmpty() && fresh.isEmpty()
    }

    private lateinit var file: File
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val format = ListSerializer(PlayEntry.serializer())
    private val _lists = MutableStateFlow(Lists())
    val lists: StateFlow<Lists> = _lists
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading
    private var plays = 0
    private var at = 0L
    private const val RETRY_MS = 10 * 60_000L

    val on: Boolean get() = Store.s.recs

    fun init(ctx: Context) {
        if (::file.isInitialized) return
        file = File(ctx.filesDir, "history.json")
        refresh()
    }

    private fun read(): List<PlayEntry> = runCatching { JSON.decodeFromString(format, file.readText()) }.getOrDefault(emptyList())

    /** Has anything been listened to yet? (the home screen says how the block fills) */
    suspend fun hasHistory(): Boolean = lock.withLock { read().isNotEmpty() }

    /** The playing track has played 30 s (or to its end): into the history; every 5th refreshes the lists. */
    fun listened(t: Track) {
        if (!on || !RecEngine.countable(t) || !::file.isInitialized) return
        io.launch {
            val added = lock.withLock {
                val h = RecEngine.withPlay(read(), t, System.currentTimeMillis() / 1000) ?: return@withLock false
                runCatching {
                    val tmp = File(file.path + ".tmp")
                    tmp.writeText(JSON.encodeToString(format, h))
                    if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
                }.isSuccess
            }
            if (!added) return@launch
            plays++
            if (plays >= RecEngine.EVERY || (_lists.value.empty && System.currentTimeMillis() - at > RETRY_MS)) refresh()
        }
    }

    /** Builds the lists again in the background; when the radio fails the old ones stay. */
    fun refresh() {
        if (!on || _loading.value || !::file.isInitialized) return
        _loading.value = true
        plays = 0
        at = System.currentTimeMillis()
        val known = Store.library.value.playlists.flatMap { it.tracks }
        io.launch {
            try {
                val hist = lock.withLock { read() }
                val r = RecEngine.recommend(hist, known) { seed -> Sources.radio(seed) }
                if (on) _lists.value = Lists(r.similar, r.fresh)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // offline or refused: the old lists stay; the next listened tracks try again
            } finally {
                _loading.value = false
            }
        }
    }

    /** The setting was turned off: the block leaves the home screen. */
    fun off() { _lists.value = Lists() }
}
