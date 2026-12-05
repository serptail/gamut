package com.gamut.core.player.auto

import com.gamut.core.model.Track
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoMiscTest {
    private val tracks = (1..50).map { Track(isrc = "I$it", title = "T$it", artist = "A", durationMs = 1) }

    @Test
    fun shuffleKeepsEverySongExactlyOnceAndIsDeterministicForASeed() {
        val a = AutoQueues.shuffled(tracks, Random(7))
        assertEquals(tracks.map { it.isrc }.toSet(), a.map { it.isrc }.toSet())
        assertEquals(tracks.size, a.size)
        assertEquals(a, AutoQueues.shuffled(tracks, Random(7)))
        assertFalse(a == tracks)
    }

    @Test
    fun onlyFetchableArtworkSurvives() {
        assertEquals("https://x.test/a.jpg", AutoArt.reachable(" https://x.test/a.jpg "))
        assertEquals("http://x.test/a.jpg", AutoArt.reachable("http://x.test/a.jpg"))
        assertNull(AutoArt.reachable("file:///data/user/0/app/covers/a.jpg"))
        assertNull(AutoArt.reachable("content://com.gamut/cover"))
        assertNull(AutoArt.reachable(""))
        assertNull(AutoArt.reachable(null))
    }

    @Test
    fun gridNeedsMostCardsToHaveAPicture() {
        assertTrue(AutoArt.gridWorthy(listOf("https://a/1", "https://a/2", null)))
        assertFalse(AutoArt.gridWorthy(listOf("https://a/1", null, null)))
        assertFalse(AutoArt.gridWorthy(listOf("https://a/1")))
        assertFalse(AutoArt.gridWorthy(emptyList()))
        assertFalse(AutoArt.gridWorthy(listOf("file:///x", "file:///y")))
    }
}
