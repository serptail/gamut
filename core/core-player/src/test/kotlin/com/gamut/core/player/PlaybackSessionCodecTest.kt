package com.gamut.core.player

import com.gamut.core.model.Track
import com.gamut.core.model.TrackSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackSessionCodecTest {
    private fun track(n: Int) = Track(isrc = "ISRC$n", title = "Song $n", artist = "Artist", durationMs = 180_000L)

    @Test
    fun tracksSurviveTheTextFormIncludingOptionalFields() {
        val full =
            Track(
                isrc = "GBAYE0601498",
                musicBrainzId = "mb-1",
                title = "A \"quoted\" title, with: punctuation",
                artist = "Артист",
                album = "Album",
                durationMs = 215_000L,
                albumArtUrl = "https://example.com/a.jpg",
                source = TrackSource.YOUTUBE,
                youtubeVideoId = "abc123",
                isExplicit = true,
                previewUrl = "https://example.com/p.m4a",
            )
        val bare = track(2)
        assertEquals(listOf(full, bare), PlaybackSessionCodec.decode(PlaybackSessionCodec.encode(listOf(full, bare))))
    }

    @Test
    fun unknownFieldsFromAFutureVersionAreIgnored() {
        val text = """[{"isrc":"X","title":"T","artist":"A","durationMs":1,"somethingNew":42}]"""
        assertEquals(listOf(Track(isrc = "X", title = "T", artist = "A", durationMs = 1L)), PlaybackSessionCodec.decode(text))
    }

    @Test
    fun garbageIsNotASession() {
        assertNull(PlaybackSessionCodec.decode("not json"))
        assertNull(PlaybackSessionCodec.decode(""))
    }
}
