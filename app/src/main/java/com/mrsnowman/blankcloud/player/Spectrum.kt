package com.mrsnowman.blankcloud.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What the music sounds like right now: the spectrum in [BANDS] bands and the strength of the beat.
 * The samples are read on their way to the speaker (no microphone, no permission), analysed ahead of
 * time and stamped with their place in the track, so the picture is drawn exactly when the sound is heard.
 */
object Spectrum {
    const val BANDS = 32
    private const val N = 1024

    class Frame(val t: Long, val bands: FloatArray, val beat: Float, val level: Float)

    private val ring = arrayOfNulls<Frame>(512)
    @Volatile private var head = 0
    @Volatile private var posUs = Long.MIN_VALUE
    @Volatile private var posAt = 0L

    private val win = FloatArray(N)
    private var fill = 0
    private var winT = 0L
    private val re = FloatArray(N)
    private val im = FloatArray(N)
    private val hann = FloatArray(N) { (0.5 - 0.5 * cos(2 * PI * it / (N - 1))).toFloat() }
    private val cosT = FloatArray(N / 2) { cos(2 * PI * it / N).toFloat() }
    private val sinT = FloatArray(N / 2) { sin(2 * PI * it / N).toFloat() }
    private val rev = IntArray(N) { i -> var x = i; var r = 0; repeat(10) { r = (r shl 1) or (x and 1); x = x shr 1 }; r }
    private var rate = 0
    private val lo = IntArray(BANDS)
    private val hi = IntArray(BANDS)
    private val tilt = FloatArray(BANDS)
    private var bassLo = 1
    private var bassHi = 4
    private var ref = 0.5f
    private val avg = FloatArray(BANDS)
    private var prevBass = 0f
    private var avgFlux = 0.01f
    private var pulse = 0f

    private fun setRate(r: Int) {
        if (r == rate || r <= 0) return
        rate = r
        val f0 = 45.0; val f1 = min(15000.0, r / 2.0 * 0.95)
        for (b in 0 until BANDS) {
            val a = f0 * (f1 / f0).pow(b / BANDS.toDouble()); val z = f0 * (f1 / f0).pow((b + 1) / BANDS.toDouble())
            lo[b] = max(1, (a * N / r).toInt()); hi[b] = max(lo[b] + 1, (z * N / r).toInt()).coerceAtMost(N / 2)
            tilt[b] = (3.0 * ln(sqrt(a * z) / 100.0) / ln(2.0)).toFloat() // +3 dB per octave: music falls off towards the top
        }
        bassLo = max(1, 40 * N / r); bassHi = max(bassLo + 1, 170 * N / r)
    }

    fun reset() {
        for (i in ring.indices) ring[i] = null
        fill = 0; posUs = Long.MIN_VALUE; pulse = 0f; prevBass = 0f
    }

    fun clock(us: Long) { if (us != Long.MIN_VALUE) { posUs = us; posAt = System.nanoTime() } }

    /** PCM on its way to the output; [pts] is where in the stream the buffer starts. */
    fun feed(src: ByteBuffer, enc: Int, ch: Int, r: Int, pts: Long) {
        val step = when (enc) { C.ENCODING_PCM_16BIT -> 2; C.ENCODING_PCM_FLOAT -> 4; C.ENCODING_PCM_24BIT -> 3; C.ENCODING_PCM_32BIT -> 4; C.ENCODING_PCM_8BIT -> 1; else -> return }
        if (ch <= 0 || r <= 0) return
        setRate(r)
        val b = src.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val frames = b.remaining() / (step * ch)
        var p = b.position()
        for (i in 0 until frames) {
            var s = 0f
            for (c in 0 until ch) {
                s += when (enc) {
                    C.ENCODING_PCM_16BIT -> b.getShort(p) / 32768f
                    C.ENCODING_PCM_FLOAT -> b.getFloat(p)
                    C.ENCODING_PCM_24BIT -> (((b.get(p + 2).toInt() shl 16) or ((b.get(p + 1).toInt() and 0xFF) shl 8) or (b.get(p).toInt() and 0xFF))) / 8388608f
                    C.ENCODING_PCM_32BIT -> b.getInt(p) / 2147483648f
                    else -> ((b.get(p).toInt() and 0xFF) - 128) / 128f
                }
                p += step
            }
            if (fill == 0) winT = pts + i * 1_000_000L / r
            win[fill++] = s / ch
            if (fill == N) { analyse(); fill = 0 }
        }
    }

    private fun analyse() {
        var sum = 0f
        for (i in 0 until N) { val v = win[i]; sum += v * v; re[rev[i]] = v * hann[i]; im[rev[i]] = 0f }
        var len = 2
        while (len <= N) {
            val half = len / 2; val stride = N / len
            var i = 0
            while (i < N) {
                for (k in 0 until half) {
                    val wr = cosT[k * stride]; val wi = -sinT[k * stride]
                    val a = i + k; val c = a + half
                    val xr = re[c] * wr - im[c] * wi; val xi = re[c] * wi + im[c] * wr
                    re[c] = re[a] - xr; im[c] = im[a] - xi; re[a] += xr; im[a] += xi
                }
                i += len
            }
            len = len shl 1
        }
        val out = FloatArray(BANDS)
        var top = 0f
        for (b in 0 until BANDS) {
            var m = 0f
            for (k in lo[b] until hi[b]) { val v = re[k] * re[k] + im[k] * im[k]; if (v > m) m = v }
            val db = 10f * log10(m / (N / 4f * (N / 4f)) + 1e-12f) + tilt[b]
            out[b] = ((db + 62f) / 52f).coerceIn(0f, 1.4f)
            if (out[b] > top) top = out[b]
        }
        // quiet and loud tracks fill the same height: the scale follows the recent maximum
        ref = max(top, ref - 0.0025f).coerceAtLeast(0.42f)
        // the shape of the spectrum, sharpened, plus what has just jumped above the band's own average:
        // a dense track is not a wall of equal bars, and every hit is seen
        for (b in 0 until BANDS) {
            val v = (out[b] / ref).coerceIn(0f, 1f)
            avg[b] += (v - avg[b]) * 0.035f
            out[b] = (0.62f * v * v + max(0f, v - avg[b]) * 3.2f).coerceIn(0f, 1f)
        }
        var bass = 0f
        for (k in bassLo until bassHi) bass += sqrt(re[k] * re[k] + im[k] * im[k])
        bass /= (bassHi - bassLo) * (N / 4f)
        val flux = max(0f, bass - prevBass)
        prevBass = bass
        avgFlux += (flux - avgFlux) * 0.03f
        pulse = max(pulse * 0.84f, min(1f, flux / (avgFlux * 3.2f + 0.004f) * 0.55f))
        val f = Frame(winT, out, pulse, sqrt(sum / N))
        val h = (head + 1) % ring.size
        ring[h] = f
        head = h
    }

    /** The frame that is being heard at this moment, or null when nothing was analysed lately. */
    fun now(): Frame? {
        val p = posUs
        if (p == Long.MIN_VALUE) return null
        val since = (System.nanoTime() - posAt) / 1000
        if (since > 600_000) return null // the player stopped feeding (pause, the end): no stale picture
        val t = p + min(since, 250_000)
        var best: Frame? = null
        for (i in ring.indices) {
            val f = ring[i] ?: continue
            if (f.t <= t && (best == null || f.t > best.t)) best = f
        }
        return best?.takeIf { t - it.t < 400_000 }
    }
}

/** Sits in front of the audio output and shows every buffer to [Spectrum]; the sound itself is not touched. */
@OptIn(UnstableApi::class)
class TapSink(sink: AudioSink) : ForwardingAudioSink(sink) {
    private var rate = 0
    private var ch = 0
    private var enc = C.ENCODING_INVALID
    private var last = Long.MIN_VALUE

    override fun configure(config: AudioSink.AudioSinkConfig) {
        val f = config.format
        rate = f.sampleRate; ch = f.channelCount
        enc = if (f.sampleMimeType == MimeTypes.AUDIO_RAW) f.pcmEncoding else C.ENCODING_INVALID
        super.configure(config)
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (presentationTimeUs != last && enc != C.ENCODING_INVALID) {
            last = presentationTimeUs
            runCatching { Spectrum.feed(buffer, enc, ch, rate, presentationTimeUs) }
        }
        val done = super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        runCatching { Spectrum.clock(super.getCurrentPositionUs(false)) }
        return done
    }

    override fun flush() { last = Long.MIN_VALUE; Spectrum.reset(); super.flush() }
    override fun reset() { last = Long.MIN_VALUE; Spectrum.reset(); super.reset() }
}
