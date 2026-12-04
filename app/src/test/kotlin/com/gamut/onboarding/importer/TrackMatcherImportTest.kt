package com.gamut.onboarding.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackMatcherImportTest {
    private fun row(
        title: String,
        artist: String,
        duration: String,
    ) = MatchSong(title, artist, duration)

    private val goinMiami = TrackMatcher.Target("Goin Miami (feat. RRoxket)", "Lil Surf Archive", 137)

    @Test
    fun `accepts the same song credited to a different artist when the length agrees`() {
        val catalog = listOf(row("Goin Miami (feat. RRoxket)", "SaintJacc", "2:17"), row("Other Song", "Someone", "3:00"))
        assertEquals("SaintJacc", TrackMatcher.bestByTitleAndLength(catalog, goinMiami)?.artist)
    }

    @Test
    fun `rejects a song of the same title with a different length`() {
        assertNull(TrackMatcher.bestByTitleAndLength(listOf(row("Goin Miami", "Someone Else", "3:45")), goinMiami))
    }

    @Test
    fun `rejects a remix even when the length matches`() {
        assertNull(TrackMatcher.bestByTitleAndLength(listOf(row("Goin Miami (Remix)", "Someone Else", "2:17")), goinMiami))
    }

    @Test
    fun `needs the wanted length to be known`() {
        val unknown = TrackMatcher.Target("Goin Miami", "Lil Surf Archive", null)
        assertNull(TrackMatcher.bestByTitleAndLength(listOf(row("Goin Miami", "SaintJacc", "2:17")), unknown))
    }

    @Test
    fun `never accepts a very short title without an artist to vouch for it`() {
        val target = TrackMatcher.Target("Yes", "Nobody", 200)
        assertNull(TrackMatcher.bestByTitleAndLength(listOf(row("Yes", "Another Band", "3:20")), target))
    }

    @Test
    fun `unrelated results produce no match at all`() {
        val junk = listOf(row("Totally Different", "X", "2:17"), row("Another Song", "Y", "2:18"))
        assertNull(TrackMatcher.best(junk, goinMiami))
        assertNull(TrackMatcher.bestByTitleAndLength(junk, goinMiami))
    }
}
