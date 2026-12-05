package com.gamut.core.player.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoIdsTest {
    private fun roundTrip(node: AutoNode) = assertEquals(node, AutoIds.parse(AutoIds.format(node)))

    @Test
    fun everyNodeShapeRoundTrips() {
        roundTrip(AutoNode.Root)
        roundTrip(AutoNode.RecentRoot)
        roundTrip(AutoNode.PlaylistIndex)
        roundTrip(AutoNode.Notice("fav"))
        roundTrip(AutoNode.Folder(AutoList.Favorites))
        roundTrip(AutoNode.Folder(AutoList.Recents))
        roundTrip(AutoNode.Folder(AutoList.Downloads))
        roundTrip(AutoNode.Folder(AutoList.Playlist(42)))
        for (list in listOf(AutoList.Favorites, AutoList.Recents, AutoList.Downloads, AutoList.Playlist(7), AutoList.Search("daft punk"))) {
            roundTrip(AutoNode.Entry(list, AutoEntry.Song("USRC17607839")))
            roundTrip(AutoNode.Entry(list, AutoEntry.Play))
            roundTrip(AutoNode.Entry(list, AutoEntry.Shuffle))
        }
    }

    @Test
    fun isrcsWithSeparatorsSurvive() {
        for (isrc in listOf("local:1234", "local:/storage/a|b.mp3", "yt:abc|def|ghi", "ÅÄÖ-ü")) {
            roundTrip(AutoNode.Entry(AutoList.Favorites, AutoEntry.Song(isrc)))
            roundTrip(AutoNode.Entry(AutoList.Playlist(3), AutoEntry.Song(isrc)))
            roundTrip(AutoNode.Entry(AutoList.Search("q"), AutoEntry.Song(isrc)))
        }
    }

    @Test
    fun searchQueriesWithSeparatorsAndUnicodeSurvive() {
        for (query in listOf("a|b", "100% pure", "sigur rós", "ac/dc & co", "x y+z", "'\"")) {
            roundTrip(AutoNode.Entry(AutoList.Search(query), AutoEntry.Song("ISRC1")))
        }
    }

    @Test
    fun garbageNeverThrowsAndNeverParses() {
        val garbage =
            listOf("", "|", "fav|", "pl|", "pl|x", "pl|x|isrc", "search", "search|only", "search|%zz|isrc", "nope|isrc", "notice|", "x".repeat(600))
        for (id in garbage) assertNull("'$id'", AutoIds.parse(id))
    }

    @Test
    fun aSearchIsNotAFolder() {
        var threw = false
        try {
            AutoIds.format(AutoNode.Folder(AutoList.Search("x")))
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun parseNeverProducesASearchFolder() {
        assertNull(AutoIds.parse("search|abc"))
    }
}
