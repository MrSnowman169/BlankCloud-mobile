package com.mrsnowman.blankcloud.player

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.mrsnowman.blankcloud.data.JSON
import com.mrsnowman.blankcloud.data.Track
import com.mrsnowman.blankcloud.net.Sources
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File

/** A folder of the local library: the app's own (files can be moved in and out) or one found on the device. */
data class Folder(val name: String, val path: String, val own: Boolean, val count: Int)

@Serializable
private data class Meta(val title: String = "", val artist: String = "", val duration: Int = 0, val cover: String = "", val mtime: Long = 0, val info: String = "",
                        val src: String = "", // the online track (its key) this file was downloaded from
                        val pcId: String = "", val pcSize: Long = 0, val pcMtime: Long = 0) // SHA-256 of the file, as the PC names it

/** A playlist being downloaded: how far it got. */
data class Batch(val name: String, val total: Int, val done: Int = 0, val failed: Int = 0, val skipped: Int = 0) {
    val finished: Boolean get() = done >= total
}

/**
 * The local player: your own files, no internet needed.
 *  - the app's folders live in <app storage>/Music; "Downloads" is where tracks saved from
 *    YouTube / SoundCloud land, and from where they can be moved to any other folder;
 *  - music already on the phone (any folder the system indexes) is listed as it is.
 * Everything ExoPlayer and the phone can decode plays untouched: FLAC, WAV, OGG, Opus, MP3, AAC / M4A.
 */
object Local {
    private lateinit var app: Context
    lateinit var root: File
        private set
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val index = java.util.concurrent.ConcurrentHashMap<String, Meta>()
    private val exts = setOf("flac", "wav", "ogg", "oga", "opus", "mp3", "m4a", "aac", "webm", "mka", "aiff", "aif", "wv", "ape", "alac", "mp4", "3gp", "amr", "mid")

    const val DOWNLOADS = "Downloads"

    private val _rev = MutableStateFlow(0)            // bumps when files change
    val rev: StateFlow<Int> = _rev
    private val _jobs = MutableStateFlow<Map<String, Float>>(emptyMap()) // downloads in progress: track key → 0…1
    val jobs: StateFlow<Map<String, Float>> = _jobs
    private val _batches = MutableStateFlow<Map<String, Batch>>(emptyMap()) // playlists being downloaded, by name
    val batches: StateFlow<Map<String, Batch>> = _batches
    // two downloads at a time, in the order they were asked for (the semaphore is fair)
    private val slots = kotlinx.coroutines.sync.Semaphore(2)

    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        root = app.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: File(app.filesDir, "Music")
        File(root, DOWNLOADS).mkdirs()
        runCatching {
            index.putAll(JSON.decodeFromString(MapSerializer(String.serializer(), Meta.serializer()), File(app.filesDir, "local.json").readText()))
        }
    }

    @Synchronized private fun saveIndex() = runCatching {
        File(app.filesDir, "local.json").writeText(JSON.encodeToString(MapSerializer(String.serializer(), Meta.serializer()), index.toMap()))
    }

    private fun isAudio(f: File) = f.isFile && f.extension.lowercase() in exts

    fun ownFolders(): List<Folder> = (root.listFiles()?.filter { it.isDirectory } ?: emptyList())
        .sortedWith(compareBy({ it.name != DOWNLOADS }, { it.name.lowercase() }))
        .map { d -> Folder(d.name, d.absolutePath, true, d.listFiles()?.count(::isAudio) ?: 0) }

    fun hasMediaPermission(): Boolean {
        val p = if (android.os.Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_AUDIO else android.Manifest.permission.READ_EXTERNAL_STORAGE
        return app.checkSelfPermission(p) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    private data class Row(val t: Track, val dir: String)

    private fun deviceRows(): List<Row> {
        if (!hasMediaPermission()) return emptyList()
        val out = ArrayList<Row>()
        val cols = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.ALBUM_ID)
        runCatching {
            app.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cols, "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} > 30000", null, MediaStore.Audio.Media.TITLE)?.use { c ->
                while (c.moveToNext()) {
                    val path = c.getString(4) ?: continue
                    if (path.startsWith(root.absolutePath)) continue // the app's own folders are listed separately
                    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
                    val art = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), c.getLong(5))
                    val artist = c.getString(2).orEmpty().takeIf { it != "<unknown>" }.orEmpty()
                    out += Row(Track(title = c.getString(1) ?: File(path).nameWithoutExtension, artist = artist,
                        duration = (c.getLong(3) / 1000).toInt(), url = uri.toString(), cover = art.toString(), source = "local"), File(path).parent.orEmpty())
                }
            }
        }
        return out
    }

    fun deviceFolders(): List<Folder> = deviceRows().groupBy { it.dir }.map { (d, rows) -> Folder(File(d).name, d, false, rows.size) }.sortedBy { it.name.lowercase() }

    suspend fun tracks(f: Folder): List<Track> = withContext(Dispatchers.IO) {
        if (!f.own) return@withContext deviceRows().filter { it.dir == f.path }.map { it.t }
        val files = File(f.path).listFiles()?.filter(::isAudio)?.sortedBy { it.name.lowercase() } ?: emptyList()
        var dirty = false
        val out = files.map { file ->
            var m = index[file.absolutePath]
            if (m == null || m.mtime != file.lastModified()) {
                m = readMeta(file, m)
                index[file.absolutePath] = m
                dirty = true
            }
            Track(title = m.title.ifBlank { file.nameWithoutExtension }, artist = m.artist, duration = m.duration,
                url = Uri.fromFile(file).toString(), cover = m.cover, source = "local", query = m.info)
        }
        if (dirty) saveIndex()
        out
    }

    /** Every local track (for the search and "all tracks"). */
    suspend fun all(): List<Track> = withContext(Dispatchers.IO) { ownFolders().flatMap { tracks(it) } + deviceRows().map { it.t } }

    private fun readMeta(file: File, old: Meta?): Meta {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.absolutePath)
            val title = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().ifBlank { old?.title.orEmpty() }
            val artist = (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)).orEmpty().ifBlank { old?.artist.orEmpty() }
            val dur = ((r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0) / 1000).toInt()
            var cover = old?.cover.orEmpty()
            r.embeddedPicture?.let { pic ->
                val dir = File(app.cacheDir, "covers").apply { mkdirs() }
                val out = File(dir, file.absolutePath.hashCode().toString(16) + ".img")
                out.writeBytes(pic)
                cover = Uri.fromFile(out).toString()
            }
            // what the file really is: "FLAC · 96 kHz · 24 bit"
            val rate = if (android.os.Build.VERSION.SDK_INT >= 31) r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() else null
            val bits = if (android.os.Build.VERSION.SDK_INT >= 31) r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull() else null
            val kbps = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.div(1000)
            val info = listOfNotNull(file.extension.uppercase(), rate?.let { "%.1f kHz".format(it / 1000.0).replace(".0 ", " ") }, bits?.let { "$it bit" },
                kbps?.takeIf { it > 0 }?.let { "$it kbps" }).joinToString(" · ")
            (old ?: Meta()).copy(title = title, artist = artist, duration = dur.takeIf { it > 0 } ?: old?.duration ?: 0,
                cover = cover, mtime = file.lastModified(), info = info)
        } catch (e: Exception) {
            (old ?: Meta()).copy(mtime = file.lastModified(), info = file.extension.uppercase())
        } finally {
            runCatching { r.release() }
        }
    }

    private fun safe(s: String) = s.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ").replace(Regex("\\s+"), " ").trim().take(120).ifBlank { "track" }

    private fun free(dir: File, name: String): File {
        var f = File(dir, name)
        var n = 2
        while (f.exists()) { f = File(dir, "${name.substringBeforeLast('.')} ($n).${name.substringAfterLast('.', "")}"); n++ }
        return f
    }

    fun createFolder(name: String): Boolean = File(root, safe(name)).mkdirs().also { _rev.value++ }

    fun deleteFolder(f: Folder) {
        if (!f.own || f.name == DOWNLOADS) return
        File(f.path).deleteRecursively(); _rev.value++
    }

    /** Copies picked files into one of the app's folders ("upload music into the app"). */
    suspend fun importFiles(uris: List<Uri>, folder: String): Int = withContext(Dispatchers.IO) {
        val dir = File(root, folder).apply { mkdirs() }
        var n = 0
        for (u in uris) runCatching {
            var name = "track"
            app.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) name = c.getString(0) ?: name }
            if (name.substringAfterLast('.', "").lowercase() !in exts) return@runCatching
            app.contentResolver.openInputStream(u)?.use { i -> free(dir, safe(name.substringBeforeLast('.')) + "." + name.substringAfterLast('.')).outputStream().use { o -> i.copyTo(o) } }
            n++
        }
        _rev.value++
        n
    }

    private fun fileOf(t: Track): File? = Uri.parse(t.url).takeIf { it.scheme == "file" }?.path?.let(::File)

    fun isOwn(t: Track) = fileOf(t)?.absolutePath?.startsWith(root.absolutePath) == true

    fun move(t: Track, folder: String): Boolean {
        val src = fileOf(t) ?: return false
        val dst = free(File(root, folder).apply { mkdirs() }, src.name)
        val ok = src.renameTo(dst)
        if (ok) { index.remove(src.absolutePath)?.let { index[dst.absolutePath] = it.copy(mtime = dst.lastModified()) }; saveIndex(); _rev.value++ }
        return ok
    }

    fun delete(t: Track): Boolean {
        val f = fileOf(t) ?: return false
        val ok = f.delete()
        if (ok) { index.remove(f.absolutePath); saveIndex(); _rev.value++ }
        return ok
    }

    // ---- downloads received from the PC (link/DownloadTransfer.kt)

    private fun localTrack(file: File, meta: Meta) = Track(
        title = meta.title.ifBlank { file.nameWithoutExtension }, artist = meta.artist, duration = meta.duration,
        url = Uri.fromFile(file).toString(), cover = meta.cover, source = "local", query = meta.info,
    )

    private fun MessageDigest.hexDigest(): String = digest().joinToString("") { "%02x".format(it.toInt() and 255) }

    /** The files of the app's folders that the PC already sent (or that are the same file): PC id → track. */
    internal suspend fun matchingPcAudio(wanted: Map<String, Long>): Map<String, Track> {
        if (wanted.isEmpty()) return emptyMap()
        val sizes = wanted.values.toSet()
        val found = mutableMapOf<String, Track>()
        var indexChanged = false
        for (dir in root.listFiles().orEmpty()) {
            if (!dir.isDirectory) continue
            for (file in dir.listFiles().orEmpty()) {
                currentCoroutineContext().ensureActive()
                if (!isAudio(file)) continue
                val size = file.length()
                if (size !in sizes) continue // only a file of a wanted size is worth hashing
                val path = file.absolutePath
                val mtime = file.lastModified()
                val meta = index[path]
                val id = if (meta != null && meta.pcId.isNotEmpty() && meta.pcSize == size && meta.pcMtime == mtime) {
                    meta.pcId
                } else {
                    val digest = MessageDigest.getInstance("SHA-256")
                    try {
                        file.inputStream().use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                digest.update(buffer, 0, count)
                            }
                        }
                    } catch (_: IOException) {
                        continue
                    }
                    if (file.length() != size || file.lastModified() != mtime) continue
                    digest.hexDigest()
                }
                if (wanted[id] != size || id in found) continue
                val info = if (meta != null && meta.mtime == mtime) meta else readMeta(file, meta)
                val indexed = info.copy(pcId = id, pcSize = size, pcMtime = mtime)
                if (indexed != meta) {
                    index[path] = indexed
                    indexChanged = true
                }
                found[id] = localTrack(file, indexed)
            }
        }
        if (indexChanged) saveIndex()
        return found
    }

    /**
     * Saves one file sent by the PC into Downloads: written to a temporary .part file,
     * kept only when its size and SHA-256 match the catalog entry.
     */
    internal suspend fun receivePcAudio(id: String, size: Long, name: String, track: Track, input: InputStream): Track {
        val extension = name.substringAfterLast('.', "").lowercase()
        if (extension !in exts || size <= 0) throw IOException("Unsupported PC download")
        val dir = File(root, DOWNLOADS).apply { mkdirs() }
        val temp = File.createTempFile(".pc-", ".part", dir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var received = 0L
            temp.outputStream().buffered().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    received += count
                    if (received > size) throw IOException("PC sent too much data")
                    digest.update(buffer, 0, count)
                    output.write(buffer, 0, count)
                }
            }
            val checksum = digest.hexDigest()
            if (received != size || checksum != id) throw IOException("Incomplete or changed PC file")
            val base = readMeta(temp, null)
            val saved = synchronized(this@Local) {
                val file = free(dir, safe(track.display.ifBlank { name.substringBeforeLast('.') }) + "." + extension)
                if (!temp.renameTo(file)) throw IOException("Could not save transferred file")
                val mtime = file.lastModified()
                val meta = base.copy(title = track.title.ifBlank { base.title }, artist = track.artist.ifBlank { base.artist },
                    duration = base.duration.takeIf { it > 0 } ?: track.duration, mtime = mtime,
                    info = base.info.replaceFirst("PART", extension.uppercase()), pcId = id, pcSize = size, pcMtime = mtime)
                index[file.absolutePath] = meta
                saveIndex().onFailure {
                    index.remove(file.absolutePath)
                    file.delete()
                }.getOrThrow()
                localTrack(file, meta)
            }
            _rev.update { it + 1 }
            return saved
        } finally {
            temp.delete()
        }
    }

    /** The downloaded file of an online track, null when it is not downloaded (or the file is gone). */
    fun savedFile(t: Track): File? {
        if (t.isLocal || t.kind.isNotEmpty()) return null
        val path = index.entries.firstOrNull { it.value.src == t.key }?.key ?: return null
        return File(path).takeIf { it.isFile }
    }

    fun isSaved(t: Track) = savedFile(t) != null

    /**
     * Downloads a whole playlist: its tracks queue up in their order, two at a time;
     * what is already downloaded (or downloading) is skipped. Progress is in [batches].
     */
    fun downloadAll(tracks: List<Track>, name: String, done: (Batch) -> Unit = {}) {
        val todo = tracks.filter { it.kind.isEmpty() && !it.isLocal }.distinctBy { it.key }
        if (todo.isEmpty() || _batches.value[name]?.finished == false) return
        val fresh = todo.filter { !isSaved(it) && !_jobs.value.containsKey(it.key) }
        _batches.update { it + (name to Batch(name, todo.size, done = todo.size - fresh.size, skipped = todo.size - fresh.size)) }
        if (fresh.isEmpty()) { finishBatch(name, done); return }
        for (t in fresh) download(t) { ok ->
            _batches.update { all -> all[name]?.let { b -> all + (name to b.copy(done = b.done + 1, failed = b.failed + if (ok) 0 else 1)) } ?: all }
            if (_batches.value[name]?.finished == true) finishBatch(name, done)
        }
    }

    private fun finishBatch(name: String, done: (Batch) -> Unit) {
        val b = _batches.value[name] ?: return
        done(b)
        io.launch { kotlinx.coroutines.delay(4000); _batches.update { it - name } } // the bar stays a moment
    }

    /** Saves an online track into Downloads, in the best quality the source gives, without re-encoding. */
    fun download(t: Track, done: (Boolean) -> Unit = {}) {
        if (t.isLocal || _jobs.value.containsKey(t.key)) return
        if (isSaved(t)) { done(true); return } // never twice
        _jobs.update { it + (t.key to 0f) } // 0 while it waits for one of the two slots
        io.launch {
            var ok = false
            var out: File? = null
            slots.acquire()
            try {
                val s = Sources.stream(t, fresh = true, forFile = true)
                val dir = File(root, DOWNLOADS).apply { mkdirs() }
                val ext = if (s.ext == "m3u8") "m4a" else s.ext
                // two downloads at once: the name is taken together with its .part file
                val (target, part) = synchronized(this@Local) {
                    var n = 1
                    var f: File
                    do { f = File(dir, safe(t.display) + (if (n > 1) " ($n)" else "") + "." + ext); n++ } while (f.exists() || File(f.absolutePath + ".part").exists())
                    f to File(f.absolutePath + ".part").also { it.createNewFile() }
                }
                out = target
                if (s.hls) {
                    // a playlist of segments: MP3 pieces are joined into one file as they are
                    val base = okhttp3.HttpUrl.Builder().scheme("https").host("x").build()
                    val list = Sources.http.newCall(okhttp3.Request.Builder().url(s.url).build()).execute().use { r ->
                        if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
                        val home = r.request.url
                        r.body!!.string().lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.mapNotNull { home.resolve(it) ?: base.resolve(it) }
                    }
                    if (list.isEmpty()) throw java.io.IOException("empty playlist")
                    part.outputStream().use { o ->
                        list.forEachIndexed { k, u ->
                            Sources.http.newCall(okhttp3.Request.Builder().url(u).build()).execute().use { r ->
                                if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
                                r.body!!.byteStream().copyTo(o)
                            }
                            _jobs.update { it + (t.key to ((k + 1f) / list.size)) }
                        }
                    }
                } else {
                    // in pieces of 1 MB: YouTube slows a download that asks for the whole file at once
                    val step = 1L shl 20
                    var got = 0L
                    var total = -1L
                    part.outputStream().use { o ->
                        while (total < 0 || got < total) {
                            val rq = okhttp3.Request.Builder().url(s.url).header("Range", "bytes=$got-${got + step - 1}").build()
                            val n = Sources.http.newCall(rq).execute().use { r ->
                                if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
                                if (r.code == 206) total = r.header("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: total
                                val whole = r.code == 200 // the server ignored the range and sent everything
                                val c = r.body!!.byteStream().copyTo(o)
                                if (whole) total = got + c
                                c
                            }
                            if (n <= 0) break
                            got += n
                            if (total > 0) _jobs.update { it + (t.key to (got.toFloat() / total)) }
                            if (total < 0 && n < step) break
                        }
                    }
                    if (got == 0L) throw java.io.IOException("empty")
                }
                part.renameTo(out)
                var cover = t.cover
                // the picture is kept next to the index, so the track looks the same offline
                if (cover.startsWith("http")) runCatching {
                    val cf = File(File(app.filesDir, "covers").apply { mkdirs() }, out.absolutePath.hashCode().toString(16) + ".img")
                    Sources.http.newCall(okhttp3.Request.Builder().url(cover).build()).execute().use { r -> cf.writeBytes(r.body!!.bytes()) }
                    cover = Uri.fromFile(cf).toString()
                }
                val base = readMeta(out, null)
                index[out.absolutePath] = base.copy(title = t.title, artist = t.artist, duration = base.duration.takeIf { it > 0 } ?: t.duration, cover = cover,
                    info = listOf(ext.uppercase(), if (s.bitrate > 0) "${s.bitrate} kbps" else "").filter { it.isNotEmpty() }.joinToString(" · "), src = t.key)
                saveIndex()
                ok = true
            } catch (e: Exception) {
                out?.let { File(it.absolutePath + ".part").delete() }
            } finally {
                slots.release()
            }
            _jobs.update { it - t.key }
            _rev.update { it + 1 }
            withContext(Dispatchers.Main) { done(ok) }
        }
    }
}
