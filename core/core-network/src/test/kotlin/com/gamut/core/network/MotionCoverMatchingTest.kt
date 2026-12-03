package com.gamut.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionCoverMatchingTest {
    private data class Rec(
        val name: String,
        val artist: String,
        val video: Boolean = false,
    )

    private fun rank(
        album: String,
        artist: String,
        vararg candidates: Rec,
    ): List<String> =
        rankAlbumCandidates(
            wantedAlbum = album,
            wantedArtist = artist,
            candidates = candidates.toList(),
            name = { it.name },
            artists = { listOf(it.artist) },
            hasVideo = { it.video },
        ).map { it.name }

    @Test fun `the album is tried before the single that shares its name`() {
        val ranked =
            rank(
                "Starboy",
                "The Weeknd",
                Rec("Starboy (feat. Daft Punk) - Single", "The Weeknd"),
                Rec("Starboy", "The Weeknd"),
            )
        assertEquals(listOf("Starboy", "Starboy (feat. Daft Punk) - Single"), ranked)
    }

    @Test fun `an exact name beats a known video on a looser match`() {
        val ranked =
            rank(
                "Blonde",
                "Frank Ocean",
                Rec("Blonde (Deluxe)", "Frank Ocean", video = true),
                Rec("Blonde", "Frank Ocean", video = false),
            )
        assertEquals(listOf("Blonde", "Blonde (Deluxe)"), ranked)
    }

    @Test fun `among equally good names the one already carrying a video goes first`() {
        val ranked =
            rank(
                "Midnights",
                "Taylor Swift",
                Rec("Midnights (3am Edition)", "Taylor Swift", video = false),
                Rec("Midnights (Moonstone Blue Edition)", "Taylor Swift", video = true),
            )
        assertEquals("Midnights (Moonstone Blue Edition)", ranked.first())
    }

    @Test fun `the catalogue order is kept when nothing else separates candidates`() {
        val ranked =
            rank(
                "Utopia",
                "Travis Scott",
                Rec("Utopia (A)", "Travis Scott"),
                Rec("Utopia (B)", "Travis Scott"),
            )
        assertEquals(listOf("Utopia (A)", "Utopia (B)"), ranked)
    }

    @Test fun `other albums and other artists are dropped`() {
        val ranked =
            rank(
                "Blonde",
                "Frank Ocean",
                Rec("Channel Orange", "Frank Ocean"),
                Rec("Blonde", "Some Cover Band"),
                Rec("Blonde", "Frank Ocean"),
            )
        assertEquals(listOf("Blonde"), ranked)
    }

    @Test fun `a featured credit on the track still finds the lead artist's release`() {
        assertEquals(
            listOf("Utopia"),
            rank("Utopia", "Travis Scott feat. Drake", Rec("Utopia", "Travis Scott")),
        )
    }

    @Test fun `artist matching accepts either side containing the other`() {
        assertTrue(artistMatches("The Weeknd", "The Weeknd & Daft Punk"))
        assertTrue(artistMatches("The Weeknd, Daft Punk", "The Weeknd"))
        assertFalse(artistMatches("The Weeknd", "Drake"))
        assertFalse(artistMatches("", "The Weeknd"))
    }

    @Test fun `any one of several credited artists is enough`() {
        assertTrue(artistMatchesAny("Daft Punk", listOf("The Weeknd", "Daft Punk")))
        assertFalse(artistMatchesAny("Drake", listOf("The Weeknd", "Daft Punk")))
    }

    @Test fun `search terms lose youtube packaging`() {
        assertEquals("Blinding Lights", cleanSearchTerm("Blinding Lights (Official Video)"))
        assertEquals("Blinding Lights", cleanSearchTerm("Blinding Lights [4K]"))
        assertEquals("The Weeknd", cleanSearchTerm("The Weeknd - Topic"))
        assertEquals("Starboy (feat. Daft Punk)", cleanSearchTerm("Starboy (feat. Daft Punk)"))
    }

    @Test fun `a featured credit does not make a title differ from the catalogue's`() {
        assertEquals(titleKey("Starboy"), titleKey("Starboy (feat. Daft Punk)"))
        assertEquals(titleKey("Starboy"), titleKey("Starboy [ft. Daft Punk]"))
        assertEquals(titleKey("Blinding Lights"), titleKey("Blinding Lights (with Someone)"))
    }

    @Test fun `other brackets still tell recordings apart`() {
        assertFalse(titleKey("Starboy") == titleKey("Starboy (Remix)"))
        assertFalse(titleKey("Starboy") == titleKey("Starboy (Live)"))
    }
}
