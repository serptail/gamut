package com.gamut.feature.search

import com.gamut.core.network.YoutubeAlbumHit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YoutubeAlbumsTest {
    private fun hit(
        name: String,
        list: String,
    ) = YoutubeAlbumHit(name, "The Band", "https://www.youtube.com/playlist?list=$list", "https://img/$list.jpg")

    private fun known(title: String) = DiscoverItem(id = "apple-album:1", title = title, subtitle = "2021", imageUrl = "")

    @Test
    fun onlyAlbumsTheCatalogLacksAreAdded() {
        val extra =
            YoutubeAlbums.missing(
                artist = "The Band",
                known = listOf(known("Night Drive")),
                hits =
                    listOf(
                        hit("Night Drive (Deluxe Edition)", "OLAK5uy_aaaaaaaaaa"),
                        hit("Lost Tapes", "OLAK5uy_bbbbbbbbbb"),
                        hit("Lost Tapes - EP", "OLAK5uy_cccccccccc"),
                    ),
            )
        assertEquals(1, extra.size)
        assertEquals("yt-album:OLAK5uy_bbbbbbbbbb", extra.single().id)
        assertEquals("Lost Tapes", extra.single().title)
        assertEquals("The Band", extra.single().subtitle)
        assertEquals("https://img/OLAK5uy_bbbbbbbbbb.jpg", extra.single().imageUrl)
    }

    @Test
    fun idsRoundTripToThePlaylistUrl() {
        val id = YoutubeAlbums.idOf("https://music.youtube.com/playlist?list=OLAK5uy_abcdefghij&si=x")
        assertEquals("yt-album:OLAK5uy_abcdefghij", id)
        assertEquals("https://www.youtube.com/playlist?list=OLAK5uy_abcdefghij", YoutubeAlbums.playlistUrl(id!!))
        assertNull(YoutubeAlbums.idOf("https://www.youtube.com/watch?v=abc"))
    }
}
