package com.mrsnowman.blankcloud.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Collections

/** The recommendation engine, the same cases as the desktop's recs_test.go. */
class RecEngineTest {
    /** A YouTube track with its own 11-character id. */
    private fun rt(artist: String, title: String): Track {
        val id = Integer.toHexString((artist + "|" + title).hashCode()).padStart(8, '0').take(8) + "abc"
        return Track(title = title, artist = artist, url = "https://www.youtube.com/watch?v=$id", source = "yt")
    }

    private fun hist(vararg ts: Track) = ts.mapIndexed { i, t -> PlayEntry(t, i.toLong()) }
    private fun titles(ts: List<Track>) = ts.joinToString(",") { it.title }

    // what comes up in the radio of several seeds ranks first; heard and kept tracks are left
    // out; "you may like" has only artists new to you; two per artist; no track in both lists
    @Test fun recommend() = runBlocking {
        val seedA = rt("Known", "Seed A"); val seedB = rt("Known", "Seed B")
        val radio = mapOf(
            "Seed A" to listOf(seedA, rt("Known", "Heard"), rt("Both", "Twice"), rt("Solo", "Once A"), rt("Kept", "Mine"), rt("Many", "M1"), rt("Many", "M2"), rt("Many", "M3")),
            "Seed B" to listOf(rt("Both", "Twice"), rt("Other", "Once B"), rt("Known", "Similar by a known artist")),
        )
        val r = RecEngine.recommend(hist(rt("Known", "Heard"), seedA, seedB), listOf(rt("Kept", "Mine"))) { radio[it.title].orEmpty() }
        assertEquals("in both radios = first: ${titles(r.fresh)}", "Twice", r.fresh.firstOrNull()?.title)
        for (x in r.similar + r.fresh) if (x.title in setOf("Heard", "Seed A", "Seed B", "Mine")) fail("${x.title} was heard or is yours")
        for (list in listOf(r.similar, r.fresh)) list.groupingBy { it.artist }.eachCount().forEach { (a, n) -> assertTrue("three of $a", n <= RecEngine.PER_ARTIST) }
        for (x in r.fresh) assertFalse("${x.title} is not new to you", x.artist == "Known" || x.artist == "Kept")
        assertTrue("similar misses the known artist: ${titles(r.similar)}", "Similar by a known artist" in titles(r.similar))
        val keys = (r.similar + r.fresh).map(RecEngine::waveKey)
        assertEquals("a track in both lists", keys.size, keys.toSet().size)
    }

    @Test fun noHistoryAndErrors() = runBlocking {
        val none = RecEngine.recommend(emptyList(), emptyList()) { emptyList() }
        assertTrue(none.similar.isEmpty() && none.fresh.isEmpty())
        try {
            RecEngine.recommend(hist(rt("A", "s")), emptyList()) { throw java.io.IOException("offline") }
            fail("the error is lost")
        } catch (_: java.io.IOException) {}
        // one radio failing is no failure: the others still count
        val half = RecEngine.recommend(hist(rt("A", "1"), rt("B", "2")), emptyList()) { s ->
            if (s.artist == "A") throw java.io.IOException("x") else listOf(rt("C", "c"))
        }
        assertEquals("c", half.fresh.single().title)
    }

    // 30 seeds → the last 20, 8 radios spread over them, read at the same time; 20 in each list
    @Test fun limits() = runBlocking {
        val h = (0 until 30).map { rt("Seed$it", "s") }
        val asked = Collections.synchronizedSet(HashSet<String>())
        val known = (0 until 30).map { rt("KnownSeed$it", "k") }
        val r = RecEngine.recommend(hist(*h.toTypedArray()), known) { s ->
            asked += s.artist
            (0 until 30).flatMap { i -> listOf(rt("New${s.artist}-$i", "x"), rt("Known${s.artist}", "$i")) }
        }
        assertEquals("radios of $asked", RecEngine.RADIOS, asked.size)
        assertTrue("the newest seed", "Seed29" in asked)
        assertTrue("the oldest of the 20", "Seed10" in asked)
        assertFalse("older than the 20", "Seed5" in asked)
        assertEquals(RecEngine.EACH, r.similar.size)
        assertEquals(RecEngine.EACH, r.fresh.size)
    }

    // the history: no local files, not the same track twice in a row, 200 kept
    @Test fun history() {
        var h = emptyList<PlayEntry>()
        h = RecEngine.withPlay(h, rt("A", "Song"), 1)!!
        assertNull("twice in a row", RecEngine.withPlay(h, rt("A", "Song"), 2))
        assertNull("a local file", RecEngine.withPlay(h, Track(title = "f", url = "file:///f.mp3", source = "local"), 2))
        assertNotNull(RecEngine.withPlay(h, rt("B", "Other"), 2))
        repeat(250) { h = RecEngine.withPlay(h, rt("X", "t$it"), it.toLong())!! }
        assertEquals(RecEngine.KEEP, h.size)
        assertEquals("t249", h.last().track.title)
    }

    @Test fun names() {
        assertEquals("Daft Punk", RecEngine.mainArtist("Daft Punk feat. Pharrell"))
        assertEquals("A", RecEngine.mainArtist("A, B & C"))
        assertEquals("rhcp", RecEngine.normName("R.H.C.P!"))
        assertEquals(listOf(0, 2, 4), RecEngine.spread((0..4).map { rt("$it", "") }, 3).map { it.artist.toInt() })
    }
}
