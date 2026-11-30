package com.gamut.core.network

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TidalMotionCoverTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val coverId = "0a1b2c3d-4e5f-6789-abcd-ef0123456789"

    @Test fun `a cover id becomes the cdn url`() {
        assertEquals(
            "https://resources.tidal.com/videos/0a1b2c3d/4e5f/6789/abcd/ef0123456789/1280x1280.mp4",
            tidalVideoUrl(coverId),
        )
    }

    @Test fun `a missing or oddly shaped cover id is no cover`() {
        assertNull(tidalVideoUrl(null))
        assertNull(tidalVideoUrl(""))
        assertNull(tidalVideoUrl("not-a-cover"))
        assertNull(tidalVideoUrl("0a1b2c3d-4e5f-6789-abcd"))
        assertNull(tidalVideoUrl("../../etc/passwd"))
    }

    @Test fun `albums parse with their credits and cover`() {
        val root =
            json.parseToJsonElement(
                """{"albums":{"items":[
                    {"title":"Starboy","artists":[{"name":"The Weeknd"},{"name":"Daft Punk"}],"videoCover":"$coverId"},
                    {"title":"Starboy (Single)","artists":[{"name":"The Weeknd"}],"videoCover":null}
                ]},"tracks":{"items":[]}}""",
            )
        val albums = parseTidalAlbums(root)
        assertEquals(2, albums.size)
        assertEquals(listOf("The Weeknd", "Daft Punk"), albums[0].artists)
        assertEquals(coverId, albums[0].videoCover)
        assertNull(albums[1].videoCover)
    }

    @Test fun `a track's album cover is read and the album takes the track's credits`() {
        val root =
            json.parseToJsonElement(
                """{"tracks":{"items":[
                    {"title":"Starboy","artists":[{"name":"The Weeknd"}],
                     "album":{"title":"Starboy","videoCover":"$coverId"}}
                ]}}""",
            )
        val track = parseTidalTracks(root).single()
        assertEquals("Starboy", track.title)
        assertEquals(coverId, track.album?.videoCover)
        assertEquals(listOf("The Weeknd"), track.album?.artists)
    }

    @Test fun `an older record with a single artist object still has its credit`() {
        val root = json.parseToJsonElement("""{"albums":{"items":[{"title":"X","artist":{"name":"Ed Sheeran"}}]}}""")
        assertEquals(listOf("Ed Sheeran"), parseTidalAlbums(root).single().artists)
    }

    @Test fun `empty sections, odd shapes and null input give empty lists not errors`() {
        assertTrue(parseTidalAlbums(null).isEmpty())
        assertTrue(parseTidalAlbums(json.parseToJsonElement("""{"albums":{"items":[]}}""")).isEmpty())
        assertTrue(parseTidalAlbums(json.parseToJsonElement("""{"albums":"nope"}""")).isEmpty())
        assertTrue(parseTidalTracks(json.parseToJsonElement("""[1,2,3]""")).isEmpty())
        assertTrue(parseTidalAlbums(json.parseToJsonElement("""{"albums":{"items":[{"videoCover":"$coverId"}]}}""")).isEmpty())
    }
}
