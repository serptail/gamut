package com.gamut.feature.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumMatchTest {
    @Test
    fun editionDecorationsDoNotChangeTheAlbum() {
        assertTrue(AlbumMatch.sameAlbum("Midnights", "Midnights (Deluxe Edition)"))
        assertTrue(AlbumMatch.sameAlbum("Divide", "Divide (Deluxe)"))
        assertTrue(AlbumMatch.sameAlbum("Folklore", "Folklore [Expanded Edition]"))
        assertTrue(AlbumMatch.sameAlbum("Currents", "Currents - EP"))
        assertTrue(AlbumMatch.sameAlbum("Thriller", "Thriller (2022 Remastered)"))
    }

    @Test
    fun differentAlbumsAreNotMerged() {
        assertFalse(AlbumMatch.sameAlbum("Divide", "Multiply"))
        assertFalse(AlbumMatch.sameAlbum("Thriller", "Thriller 25"))
        assertFalse(AlbumMatch.sameAlbum("", ""))
    }

    @Test
    fun aTitleThatIsOnlyDecorationKeepsItsOwnText() {
        assertEquals("deluxe", AlbumMatch.key("(Deluxe)"))
    }

    @Test
    fun artistsMatchOnContainmentAfterFolding() {
        assertTrue(AlbumMatch.sameArtist("Beyoncé", "Beyonce"))
        assertTrue(AlbumMatch.sameArtist("Drake", "Drake & Future"))
        assertFalse(AlbumMatch.sameArtist("Drake", "Dragonforce"))
        assertFalse(AlbumMatch.sameArtist("", "Drake"))
    }

    @Test
    fun yearsAreNotArtistNames() {
        assertTrue(AlbumMatch.isYear("2019"))
        assertTrue(AlbumMatch.isYear(" 1999 "))
        assertFalse(AlbumMatch.isYear("Drake"))
        assertFalse(AlbumMatch.isYear("20190"))
    }
}
