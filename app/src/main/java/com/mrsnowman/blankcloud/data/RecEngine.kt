package com.mrsnowman.blankcloud.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable

/*
 * Recommendations, the same logic as the desktop's 2.20 (recs.go), in plain Kotlin so it is tested
 * on the JVM (app/src/test):
 *   - "For you": 20 tracks in the style of the last 20 you listened to;
 *   - "You may like": 20 tracks by artists new to you.
 * The last 20 different listened tracks are the seeds. YouTube Music's radio of up to 8 of them
 * (spread from the newest to the oldest; the same source as the wave) is read at the same time,
 * and every track found scores more when it comes up in the radio of several seeds (that is what
 * "the same style" means here), near the top of a radio and for newer seeds. Tracks you already
 * heard or keep in your playlists are left out, no artist more than twice in one list.
 */
object RecEngine {
    const val SEEDS = 20     // the last tracks the recommendations follow
    const val RADIOS = 8     // radios read for one refresh
    const val EACH = 20      // tracks in each of the two lists
    const val PER_ARTIST = 2 // tracks of one artist in one list
    const val MIN_PLAY = 30  // seconds of a track that make it "listened"
    const val EVERY = 5      // listened tracks between two refreshes
    const val KEEP = 200     // entries kept in the history

    private val ytIdRe = Regex("(?:v=|youtu\\.be/|/shorts/)([A-Za-z0-9_-]{11})")

    /** One track whatever list it came from: the YouTube id, or artist|title. */
    fun waveKey(t: Track): String = ytIdRe.find(t.url)?.groupValues?.get(1) ?: (t.artist + "|" + t.title).lowercase()

    /** "A feat. B", "A, B", "A & B" → A */
    fun mainArtist(name: String): String {
        val low = name.lowercase()
        var cut = name.length
        for (sep in listOf(",", " & ", " feat", " ft.", " x ", " и ", " and ")) {
            val i = low.indexOf(sep)
            if (i in 1 until cut) cut = i
        }
        return name.substring(0, cut).trim()
    }

    fun normName(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    private fun artistOf(t: Track) = normName(mainArtist(t.artist))

    /** the last [n] different tracks, the newest first */
    fun recentSeeds(h: List<PlayEntry>, n: Int = SEEDS): List<Track> {
        val seen = HashSet<String>()
        val out = ArrayList<Track>()
        for (i in h.indices.reversed()) {
            if (out.size >= n) break
            if (seen.add(waveKey(h[i].track))) out += h[i].track
        }
        return out
    }

    /** up to [n] of the seeds, evenly from the newest to the oldest */
    fun spread(seeds: List<Track>, n: Int = RADIOS): List<Track> =
        if (seeds.size <= n) seeds else List(n) { i -> seeds[i * (seeds.size - 1) / (n - 1)] }

    /** May this listened track go into the history? (online tracks only, as on the desktop) */
    fun countable(t: Track) = t.kind.isEmpty() && t.title.isNotEmpty() && !t.isLocal

    /** The history with [t] added; null when it is not added (a local file, the same track twice in a row). */
    fun withPlay(h: List<PlayEntry>, t: Track, at: Long): List<PlayEntry>? {
        if (!countable(t)) return null
        if (h.isNotEmpty() && waveKey(h.last().track) == waveKey(t)) return null
        return (h + PlayEntry(t.copy(info = ""), at)).takeLast(KEEP)
    }

    class Result(val similar: List<Track>, val fresh: List<Track>)

    private class Cand(val t: Track) { var score = 0.0; var hits = 0 }

    /**
     * Builds the two lists. [fetch] is the radio of a seed; [known] are the tracks of your playlists.
     * No history: two empty lists. Every radio failing: the first error is thrown (the old lists stay).
     */
    suspend fun recommend(hist: List<PlayEntry>, known: List<Track>, fetch: suspend (Track) -> List<Track>): Result {
        val seeds = recentSeeds(hist)
        if (seeds.isEmpty()) return Result(emptyList(), emptyList())
        val picked = spread(seeds)
        val radios: List<Result1> = coroutineScope {
            picked.map { s -> async { runCatching { fetch(s) }.fold({ Result1(it, null) }, { Result1(emptyList(), it) }) } }.awaitAll()
        }
        val heard = HashSet<String>(); val knownArt = HashSet<String>()
        for (e in hist) { heard += waveKey(e.track); knownArt += artistOf(e.track) }
        for (t in known) { heard += waveKey(t); knownArt += artistOf(t) }
        val cands = LinkedHashMap<String, Cand>()
        var ok = 0
        radios.forEachIndexed { i, r ->
            if (r.error != null) return@forEachIndexed
            ok++
            val weight = 1 + (picked.size - i).toDouble() / picked.size // the newer the seed, the more it counts
            r.tracks.forEachIndexed { p, t ->
                val k = waveKey(t)
                if (t.kind.isNotEmpty() || t.title.isEmpty() || k in heard) return@forEachIndexed
                val c = cands.getOrPut(k) { Cand(t) }
                c.hits++
                c.score += weight * (1 - 0.5 * p / maxOf(1, r.tracks.size))
            }
        }
        if (ok == 0) radios.firstNotNullOfOrNull { it.error }?.let { throw it }
        val all = cands.values.onEach { it.score *= it.hits } // in the radio of several seeds = the same style
            .sortedWith(compareByDescending<Cand> { it.score }.thenBy { waveKey(it.t) })
        val used = HashSet<String>()
        fun take(want: (Cand) -> Boolean): List<Track> {
            val per = HashMap<String, Int>()
            val out = ArrayList<Track>()
            for (c in all) {
                if (out.size == EACH) break
                val a = artistOf(c.t)
                if (waveKey(c.t) in used || (per[a] ?: 0) >= PER_ARTIST || !want(c)) continue
                per[a] = (per[a] ?: 0) + 1
                used += waveKey(c.t)
                out += c.t
            }
            return out
        }
        val fresh = take { artistOf(it.t) !in knownArt }
        val similar = take { true }
        return Result(similar, fresh)
    }

    private class Result1(val tracks: List<Track>, val error: Throwable?)
}

/** A listened track and when (history.json). */
@Serializable
data class PlayEntry(val track: Track, val at: Long = 0)
