package com.gamut.core.player

import com.gamut.core.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSessionTest {
    private fun track(n: Int) = Track(isrc = "ISRC$n", title = "Song $n", artist = "Artist", durationMs = 180_000L)

    @Test
    fun aSmallQueueIsKeptAsItIs() {
        val tracks = (0 until 40).map(::track)
        val (kept, index) = PlaybackSession.capped(tracks, 7)
        assertEquals(tracks, kept)
        assertEquals(7, index)
    }

    @Test
    fun aHugeQueueKeepsAWindowThatStillHoldsThePlayingSong() {
        val tracks = (0 until 5_000).map(::track)
        for (playing in listOf(0, 1, 120, 2_500, 4_899, 4_999)) {
            val (kept, index) = PlaybackSession.capped(tracks, playing)
            assertEquals(PlaybackSession.MAX_TRACKS, kept.size)
            assertEquals("index $playing", tracks[playing], kept[index])
        }
    }

    @Test
    fun theWindowKeepsSomeHistoryBehindThePlayingSong() {
        val tracks = (0 until 5_000).map(::track)
        val (_, index) = PlaybackSession.capped(tracks, 2_500)
        assertTrue(index > 0)
    }
}
