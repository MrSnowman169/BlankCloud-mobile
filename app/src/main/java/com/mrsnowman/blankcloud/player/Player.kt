package com.mrsnowman.blankcloud.player

import android.content.ComponentName
import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.mrsnowman.blankcloud.data.EqPreset
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.data.Track
import com.mrsnowman.blankcloud.net.Sources
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentHashMap

data class PlayState(
    val queue: List<Track> = emptyList(),
    val index: Int = -1,
    val name: String = "",
    val playing: Boolean = false,      // wants to play (not paused)
    val buffering: Boolean = false,
    val wave: Boolean = false,
    val shuffle: Boolean = false,
    val repeat: Int = 0,
    val error: String = "",
) {
    val track: Track? get() = queue.getOrNull(index)
}

/**
 * The phone's own player: one ExoPlayer for online streams and local files (FLAC, WAV, OGG,
 * Opus, MP3, AAC/M4A — decoded by the system, output in float so hi-res files are not cut to 16 bit).
 * The service wraps it in a media session: background playback, lock screen, headset keys.
 */
@OptIn(UnstableApi::class)
object Player {
    private lateinit var app: Context
    lateinit var exo: ExoPlayer
        private set
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val byKey = ConcurrentHashMap<String, Track>()
    private val _state = MutableStateFlow(PlayState())
    val state: StateFlow<PlayState> = _state
    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var waveJob: Job? = null
    private var retried = ""
    private var controller: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null

    const val HOST = "blankcloud.invalid"

    // SoundCloud serves HLS playlists, YouTube plain files; the exceptions are remembered
    private val hlsKeys = java.util.Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val progKeys = java.util.Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private fun isHls(t: Track) = !t.isLocal && t.key !in progKeys && (t.source == "sc" || t.url.contains("soundcloud.com") || t.key in hlsKeys)

    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        // online tracks are queued as placeholder links and turned into a real stream link
        // only when the player opens them: a link lives a few hours, a queue lives longer
        val resolving = ResolvingDataSource.Factory(
            DefaultDataSource.Factory(app, OkHttpDataSource.Factory(Sources.http))
        ) { spec: DataSpec ->
            if (spec.uri.host != HOST) spec
            else {
                val t = byKey[spec.uri.getQueryParameter("k").orEmpty()] ?: throw java.io.IOException("unknown track")
                val wantHls = isHls(t)
                val s = runBlocking { Sources.stream(t, fresh = retried == t.key, hls = wantHls) }
                if (s.hls != wantHls) { // built for the wrong kind of stream: rebuild this item and try again
                    if (s.hls) hlsKeys.add(t.key) else progKeys.add(t.key)
                    throw java.io.IOException("stream kind changed")
                }
                spec.withUri(Uri.parse(s.url))
            }
        }
        // every buffer passes the tap on its way out: that is what the visualizer and the live cover see
        val renderers = object : DefaultRenderersFactory(app) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): androidx.media3.exoplayer.audio.AudioSink? =
                super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams)?.let { TapSink(it) }
        }
        exo = ExoPlayer.Builder(app, renderers.setEnableAudioFloatOutput(true))
            .setMediaSourceFactory(DefaultMediaSourceFactory(app).setDataSourceFactory(resolving))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(Store.s.pauseOnUnplug) // headphones unplugged / Bluetooth gone: pause (Settings → Sound)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        exo.addListener(object : androidx.media3.common.Player.Listener {
            override fun onEvents(player: androidx.media3.common.Player, events: androidx.media3.common.Player.Events) = sync()
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { retried = ""; sync(); maybeRefill() }
            override fun onAudioSessionIdChanged(audioSessionId: Int) { applyEq(Store.s.eq); applyBoost(Store.s.boost) }
            override fun onPlayerError(error: PlaybackException) {
                val t = _state.value.track
                // an expired or refused link: ask for a fresh one once, then skip the track
                if (t != null && !t.isLocal && retried != t.key && Local.savedFile(t) == null) {
                    retried = t.key
                    val i = exo.currentMediaItemIndex
                    exo.replaceMediaItem(i, item(t)) // picks up a changed stream kind
                    exo.prepare()
                } else {
                    _state.value = _state.value.copy(error = t?.display.orEmpty())
                    if (exo.hasNextMediaItem()) { exo.seekToNextMediaItem(); exo.prepare() }
                }
            }
        })
        val s = Store.s
        _state.value = _state.value.copy(shuffle = s.shuffle, repeat = s.repeat)
        applyModes()
        // the recommendations follow what you listened to: 30 s of a track, or to its end
        scope.launch { while (true) { kotlinx.coroutines.delay(1000); listenTick() } }
        // binding a controller keeps the service (notification, background) alive with the player
        controller = MediaController.Builder(app, SessionToken(app, ComponentName(app, PlaybackService::class.java))).buildAsync()
    }

    private fun item(t: Track): MediaItem {
        byKey[t.key] = t
        // a downloaded track plays from its file, from any playlist, with or without the internet
        val saved = if (t.isLocal) null else Local.savedFile(t)
        val uri = when {
            t.isLocal -> Uri.parse(t.url)
            saved != null -> Uri.fromFile(saved)
            else -> Uri.Builder().scheme("https").authority(HOST).appendQueryParameter("k", t.key).build()
        }
        return MediaItem.Builder().setMediaId(t.key).setUri(uri).setMimeType(if (saved == null && isHls(t)) androidx.media3.common.MimeTypes.APPLICATION_M3U8 else null).setMediaMetadata(
            MediaMetadata.Builder().setTitle(t.title).setArtist(t.artist)
                .setArtworkUri(t.cover.takeIf { it.isNotEmpty() }?.let(Uri::parse)).build()
        ).build()
    }

    private var heardKey = ""      // the item whose playing time is counted
    private var heardSec = 0       // seconds of it played
    private var heardDone = false  // already went into the history

    private fun listenTick() {
        if (exo.mediaItemCount == 0) return
        val key = exo.currentMediaItem?.mediaId.orEmpty()
        if (key != heardKey) { heardKey = key; heardSec = 0; heardDone = false }
        if (heardDone || !exo.isPlaying) return
        heardSec++
        val dur = duration
        if (heardSec >= com.mrsnowman.blankcloud.data.RecEngine.MIN_PLAY || (dur > 0 && position >= dur - 1.5)) {
            heardDone = true
            (byKey[key] ?: _state.value.track)?.let(Recs::listened)
        }
    }

    private fun sync() {
        val st = _state.value
        _state.value = st.copy(
            index = if (exo.mediaItemCount == 0) -1 else exo.currentMediaItemIndex,
            playing = exo.playWhenReady && exo.playbackState != androidx.media3.common.Player.STATE_IDLE,
            buffering = exo.playbackState == androidx.media3.common.Player.STATE_BUFFERING,
        )
    }

    val position: Double get() = exo.currentPosition / 1000.0
    val duration: Double
        get() = exo.duration.takeIf { it != C.TIME_UNSET && it > 0 }?.div(1000.0)
            ?: _state.value.track?.duration?.toDouble() ?: 0.0

    fun play(tracks: List<Track>, index: Int, name: String, positionSec: Double = 0.0, wave: Boolean = false) {
        val q = tracks.filter { it.kind.isEmpty() }
        if (q.isEmpty()) return
        val sel = tracks.getOrNull(index)
        val i = q.indexOfFirst { it.key == sel?.key }.coerceAtLeast(0)
        waveJob?.cancel()
        _state.value = _state.value.copy(queue = q, name = name, wave = wave, error = "")
        exo.setMediaItems(q.map(::item), i, (positionSec * 1000).toLong())
        exo.prepare()
        exo.play()
        maybeRefill()
    }

    fun toggle() { if (exo.playWhenReady) exo.pause() else { if (exo.playbackState == androidx.media3.common.Player.STATE_IDLE) exo.prepare(); exo.play() } }
    fun pause() = exo.pause()
    fun next() { if (exo.hasNextMediaItem()) exo.seekToNextMediaItem() else if (_state.value.repeat == 1) exo.seekTo(0, 0) }
    fun prev() { if (exo.currentPosition > 4000 || !exo.hasPreviousMediaItem()) exo.seekTo(0) else exo.seekToPreviousMediaItem() }
    fun seek(sec: Double) = exo.seekTo((sec * 1000).toLong())
    fun jump(i: Int) { if (i in 0 until exo.mediaItemCount) { exo.seekTo(i, 0); exo.play() } }

    fun toggleShuffle() { _state.value = _state.value.copy(shuffle = !_state.value.shuffle); persistModes() }
    fun cycleRepeat() { _state.value = _state.value.copy(repeat = (_state.value.repeat + 1) % 4); persistModes(); maybeRefill() }
    fun setModes(shuffle: Boolean, repeat: Int) { _state.value = _state.value.copy(shuffle = shuffle, repeat = repeat.coerceIn(0, 3)); persistModes() }

    private fun persistModes() {
        val st = _state.value
        Store.update { it.copy(shuffle = st.shuffle, repeat = st.repeat) }
        applyModes()
    }

    private fun applyModes() {
        val st = _state.value
        exo.shuffleModeEnabled = st.shuffle
        exo.repeatMode = when (st.repeat) {
            1 -> androidx.media3.common.Player.REPEAT_MODE_ALL
            2 -> androidx.media3.common.Player.REPEAT_MODE_ONE
            else -> androidx.media3.common.Player.REPEAT_MODE_OFF
        }
    }

    /** The wave: an endless queue of tracks similar to what plays now. */
    fun toggleWave(seed: Track? = null) {
        val st = _state.value
        if (st.wave) { _state.value = st.copy(wave = false); waveJob?.cancel(); return }
        val s = seed ?: st.track ?: return
        if (st.track?.key != s.key) play(listOf(s), 0, "≈", wave = true)
        else {
            // keep what plays, drop the rest of the list, fill with similar tracks
            val i = exo.currentMediaItemIndex
            if (exo.mediaItemCount > i + 1) exo.removeMediaItems(i + 1, exo.mediaItemCount)
            _state.value = st.copy(queue = st.queue.take(i + 1), wave = true)
            maybeRefill()
        }
    }

    /** A new stream quality: the cached links are for the old one, so the current track is reopened where it is. */
    fun reload() {
        val t = _state.value.track ?: return
        if (t.isLocal) return
        val i = exo.currentMediaItemIndex; val pos = exo.currentPosition
        exo.replaceMediaItem(i, item(t)); exo.seekTo(i, pos); exo.prepare()
    }

    private fun maybeRefill() {
        val st = _state.value
        val want = st.wave || st.repeat == 3
        if (!want || waveJob?.isActive == true) return
        val left = st.queue.size - 1 - st.index
        if (left > 2 || st.queue.isEmpty()) return
        val seed = st.track ?: st.queue.last()
        if (seed.isLocal) return
        waveJob = scope.launch {
            val more = runCatching { Sources.radio(seed) }.getOrDefault(emptyList())
            val have = _state.value.queue.map { it.key }.toSet()
            val add = more.filter { it.key !in have }.take(25)
            if (add.isNotEmpty() && (_state.value.wave || _state.value.repeat == 3)) {
                _state.value = _state.value.copy(queue = _state.value.queue + add)
                exo.addMediaItems(add.map(::item))
                if (exo.playbackState == androidx.media3.common.Player.STATE_ENDED) { exo.seekToNextMediaItem(); exo.prepare(); exo.play() }
            }
        }
    }

    // ---------- volume above 100 % ----------

    private var loud: android.media.audiofx.LoudnessEnhancer? = null
    private var loudId = C.AUDIO_SESSION_ID_UNSET

    /** 100…200 %, the same curve as on the desktop (mpv): 200 % is about +18 dB, held back by a limiter. */
    /** On: the music pauses when wired or Bluetooth headphones go away. Off: it goes on, from the speaker. */
    fun setPauseOnUnplug(on: Boolean) {
        Store.update { it.copy(pauseOnUnplug = on) }
        if (::exo.isInitialized) exo.setHandleAudioBecomingNoisy(on)
    }

    fun applyBoost(pct: Int) {
        runCatching {
            val id = exo.audioSessionId
            if (id == C.AUDIO_SESSION_ID_UNSET) return
            if (loud == null || loudId != id) { loud?.release(); loud = android.media.audiofx.LoudnessEnhancer(id); loudId = id }
            val gain = if (pct > 100) (6000 * kotlin.math.log10(pct.coerceAtMost(200) / 100.0)).toInt() else 0
            loud?.setTargetGain(gain)
            loud?.enabled = gain > 0
        }
    }

    // ---------- equalizer ----------

    data class EqInfo(val bands: List<Int>, val min: Int, val max: Int) // centre Hz, range in millibel

    fun eqInfo(): EqInfo? = runCatching {
        val e = eq ?: Equalizer(0, exo.audioSessionId).also { eq = it }
        EqInfo((0 until e.numberOfBands).map { e.getCenterFreq(it.toShort()) / 1000 }, e.bandLevelRange[0].toInt(), e.bandLevelRange[1].toInt())
    }.getOrNull()

    fun applyEq(p: EqPreset) {
        runCatching {
            val id = exo.audioSessionId
            if (id == C.AUDIO_SESSION_ID_UNSET) return
            eq?.release(); bass?.release()
            val e = Equalizer(0, id).also { eq = it }
            val lo = e.bandLevelRange[0].toInt(); val hi = e.bandLevelRange[1].toInt()
            for (b in 0 until e.numberOfBands) e.setBandLevel(b.toShort(), (p.bands.getOrElse(b) { 0 }).coerceIn(lo, hi).toShort())
            e.enabled = p.enabled
            bass = BassBoost(0, id).also { if (it.strengthSupported) it.setStrength(p.bass.coerceIn(0, 1000).toShort()); it.enabled = p.enabled && p.bass > 0 }
        }
    }
}
