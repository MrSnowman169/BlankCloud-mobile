package com.mrsnowman.blankcloud.link

import com.mrsnowman.blankcloud.data.Device
import com.mrsnowman.blankcloud.data.JSON
import com.mrsnowman.blankcloud.data.Playlist
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.data.Track
import com.mrsnowman.blankcloud.player.Local
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable
import okhttp3.Response
import java.io.IOException

@Serializable
private data class DownloadedFile(val id: String, val name: String, val size: Long, val track: Track)

@Serializable
private data class DownloadedList(val id: String, val name: String, val tracks: List<String>)

@Serializable
private data class DownloadCatalog(
    val id: Long = 0,
    val tracks: List<DownloadedFile> = emptyList(),
    val playlists: List<DownloadedList> = emptyList(),
)

internal data class PcDownloadStatus(
    val running: Boolean = false,
    val completed: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val received: Int = 0,
    val playlists: Int = 0,
    val failed: Int = 0,
    val connectionError: Boolean = false,
)

private val checksum = Regex("[0-9a-f]{64}")

internal suspend fun receiveDownloads(
    device: Device,
    request: (String) -> Response,
    acknowledge: (Long) -> Unit,
    progress: (PcDownloadStatus) -> Unit,
): PcDownloadStatus {
    val catalog = request("downloads").use { response ->
        if (!response.isSuccessful) throw IOException("PC catalog HTTP ${response.code}")
        val body = response.body ?: throw IOException("Empty PC catalog")
        JSON.decodeFromString<DownloadCatalog>(body.string())
    }
    val files = catalog.tracks.associateBy { it.id }
    val have = Local.matchingPcAudio(files.mapValues { it.value.size }).toMutableMap()
    val pending = files.values.filter { it.id !in have }
    var status = PcDownloadStatus(running = true, total = pending.size)
    progress(status)
    for (file in pending) {
        currentCoroutineContext().ensureActive()
        try {
            if (!checksum.matches(file.id) || file.size <= 0) throw IOException("Invalid PC audio entry")
            have[file.id] = request("downloads/${file.id}").use { response ->
                if (!response.isSuccessful) throw IOException("PC audio HTTP ${response.code}")
                val body = response.body ?: throw IOException("Empty PC audio")
                Local.receivePcAudio(file.id, file.size, file.name, file.track, body.byteStream())
            }
            status = status.copy(received = status.received + 1)
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            status = status.copy(failed = status.failed + 1)
        }
        status = status.copy(done = status.done + 1)
        progress(status)
    }
    val lists = catalog.playlists.mapNotNull { list ->
        if (list.name.isBlank() || !checksum.matches(list.id) || list.tracks.isEmpty()) return@mapNotNull null
        val tracks = list.tracks.mapNotNull { id ->
            val local = have[id]
            val desktop = files[id]?.track
            if (local == null || desktop == null) local
            else local.copy(title = desktop.title.ifBlank { local.title }, artist = desktop.artist.ifBlank { local.artist })
        }
        if (tracks.size != list.tracks.size) return@mapNotNull null
        Playlist(name = list.name, origin = "${Store.PC_PLAYLIST}${device.id}/${list.id}", tracks = tracks)
    }
    val changed = Store.receivePcPlaylists(lists)
    if (catalog.id > 0 && status.failed == 0) acknowledge(catalog.id)
    return status.copy(running = false, completed = true, playlists = changed)
}
