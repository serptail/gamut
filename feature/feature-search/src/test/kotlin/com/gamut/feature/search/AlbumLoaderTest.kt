package com.gamut.feature.search

import com.gamut.core.model.TrackSource
import com.gamut.core.network.AppleLookupItem
import com.gamut.core.network.AppleLookupResponse
import com.gamut.core.network.ItunesApi
import com.gamut.core.network.ItunesSearchResponse
import com.gamut.core.network.YoutubeAlbumHit
import com.gamut.core.network.YoutubeCandidate
import com.gamut.core.network.YoutubeMusicSearchSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class AlbumLoaderTest {
    private val item = DiscoverItem(id = "apple-album:1", title = "Night Drive", subtitle = "2021", imageUrl = "https://art/1.jpg")

    private fun collection(
        id: Long,
        name: String = "Night Drive",
        artist: String = "The Band",
    ) = AppleLookupItem(wrapperType = "collection", collectionId = id, collectionName = name, artistName = artist)

    private fun song(
        id: Long,
        name: String,
    ) = AppleLookupItem(wrapperType = "track", kind = "song", trackId = id, trackName = name, artistName = "The Band", trackTimeMillis = 200_000L)

    private class FakeItunes(
        val lookup: (String) -> List<AppleLookupItem>,
        val search: () -> List<AppleLookupItem> = { emptyList() },
        /** Answers for any storefront other than the US, which [lookup] answers. */
        val other: (String, String) -> List<AppleLookupItem> = { _, _ -> emptyList() },
    ) : ItunesApi {
        val lookedUp = mutableListOf<String>()

        override suspend fun lookupAll(
            id: String,
            entity: String?,
            limit: Int,
            country: String,
        ): AppleLookupResponse {
            lookedUp += id
            return AppleLookupResponse(results = if (country == "US") lookup.invoke(id) else other(id, country))
        }

        override suspend fun searchArtists(
            term: String,
            entity: String,
            limit: Int,
            country: String,
        ): AppleLookupResponse = AppleLookupResponse(results = search())

        override suspend fun search(
            term: String,
            media: String,
            entity: String,
            limit: Int,
            country: String,
        ): Response<ItunesSearchResponse> = throw NotImplementedError()

        override suspend fun lookup(
            id: String,
            entity: String,
        ): Response<ItunesSearchResponse> = throw NotImplementedError()
    }

    private class FakeYoutube(
        val albums: List<YoutubeAlbumHit> = emptyList(),
        val tracks: List<YoutubeCandidate> = emptyList(),
    ) : YoutubeMusicSearchSource {
        override suspend fun searchSongs(query: String) = emptyList<YoutubeCandidate>()

        override suspend fun searchBroad(query: String) = emptyList<YoutubeCandidate>()

        override suspend fun searchAlbums(query: String) = albums

        override suspend fun albumTracks(playlistUrl: String) = tracks
    }

    private fun yt(
        id: String,
        title: String,
        channel: String = "The Band - Topic",
    ) = YoutubeCandidate(id, title, channel, true, 180_000L, 0L, "songs", true)

    private fun load(
        itunes: ItunesApi,
        youtube: YoutubeMusicSearchSource = FakeYoutube(),
        target: DiscoverItem = item,
    ) = runBlocking { AlbumLoader(itunes, youtube).load(target) { null } }

    @Test
    fun loadsTheAlbumFromApple() {
        val result = load(FakeItunes({ listOf(collection(1), song(10, "One"), song(11, "Two")) }))
        result as AlbumLoad.Loaded
        assertEquals("apple", result.source)
        assertEquals(listOf("One", "Two"), result.album.tracks.map { it.title })
        assertEquals("The Band", result.album.artist)
    }

    @Test
    fun aFailedFirstRequestIsRetriedOnce() {
        var calls = 0
        val result =
            load(
                FakeItunes({
                    if (calls++ == 0) throw IOException("boom") else listOf(collection(1), song(10, "One"))
                }),
            )
        result as AlbumLoad.Loaded
        assertEquals("apple", result.source)
        assertEquals(2, calls)
    }

    @Test
    fun anEmptyAlbumFallsBackToAnotherEditionOfTheSameAlbum() {
        val itunes =
            FakeItunes(
                lookup = { id -> if (id == "1") listOf(collection(1)) else listOf(collection(2), song(20, "Edition Song")) },
                search = { listOf(collection(1), collection(2, "Night Drive (Deluxe Edition)"), collection(3, "Other Record")) },
            )
        val result = load(itunes)
        result as AlbumLoad.Loaded
        assertEquals("apple-edition", result.source)
        assertEquals("apple-album:1", result.album.id)
        assertEquals(listOf("Edition Song"), result.album.tracks.map { it.title })
        assertTrue("an unrelated album must not be tried", "3" !in itunes.lookedUp)
    }

    @Test
    fun youtubeMusicIsTheLastResortAndItsTracksPlayDirectly() {
        val youtube =
            FakeYoutube(
                albums = listOf(YoutubeAlbumHit("Night Drive", "The Band", "https://music.youtube.com/playlist?list=OLAK5uy_abcdefghij", null)),
                tracks = listOf(yt("aaaaaaaaaaa", "The Band - Intro"), yt("bbbbbbbbbbb", "Closer"), yt("aaaaaaaaaaa", "dupe")),
            )
        val result = load(FakeItunes({ listOf(collection(1)) }), youtube)
        result as AlbumLoad.Loaded
        assertEquals("youtube", result.source)
        assertEquals(2, result.album.tracks.size)
        val first = result.album.tracks.first()
        assertEquals(TrackSource.YOUTUBE, first.source)
        assertEquals("youtube:aaaaaaaaaaa", first.isrc)
        assertEquals("aaaaaaaaaaa", first.youtubeVideoId)
        assertEquals("The Band", first.artist)
        assertEquals("Intro", first.title)
        assertEquals("Night Drive", first.album)
    }

    @Test
    fun anAlbumWithoutSongsInTheUsStoreIsFoundInAnotherStorefront() {
        val result =
            load(
                FakeItunes(
                    lookup = { listOf(collection(1)) },
                    other = { _, _ -> listOf(collection(1), song(10, "Regional Song")) },
                ),
            )
        result as AlbumLoad.Loaded
        assertTrue(result.source.startsWith("apple-") && result.source != "apple-edition")
        assertEquals(listOf("Regional Song"), result.album.tracks.map { it.title })
        assertEquals("apple-album:1", result.album.id)
    }

    @Test
    fun anAlbumThatCameFromYoutubeLoadsItsPlaylistDirectly() {
        val itunes = FakeItunes({ error("iTunes must not be asked about a YouTube-only album") })
        val youtube = FakeYoutube(tracks = listOf(yt("aaaaaaaaaaa", "Opener"), yt("bbbbbbbbbbb", "Closer")))
        val target = DiscoverItem(id = "yt-album:OLAK5uy_abcdefghij", title = "Lost Tapes", subtitle = "The Band", imageUrl = "")
        val result = load(itunes, youtube, target)
        result as AlbumLoad.Loaded
        assertEquals("youtube", result.source)
        assertEquals("The Band", result.album.artist)
        assertEquals(listOf("youtube:aaaaaaaaaaa", "youtube:bbbbbbbbbbb"), result.album.tracks.map { it.isrc })
        assertTrue(itunes.lookedUp.isEmpty())
    }

    @Test
    fun aYoutubePlaylistThatReturnsNothingIsAFailureSoRetryIsOffered() {
        val target = DiscoverItem(id = "yt-album:OLAK5uy_abcdefghij", title = "Lost Tapes", subtitle = "The Band", imageUrl = "")
        assertTrue(load(FakeItunes({ emptyList() }), FakeYoutube(), target) is AlbumLoad.Failed)
    }

    @Test
    fun aDifferentYoutubeAlbumIsRejected() {
        val youtube =
            FakeYoutube(
                albums = listOf(YoutubeAlbumHit("Day Drive", "The Band", "https://music.youtube.com/playlist?list=OLAK5uy_abcdefghij", null)),
                tracks = listOf(yt("aaaaaaaaaaa", "Wrong")),
            )
        assertTrue(load(FakeItunes({ listOf(collection(1)) }), youtube) is AlbumLoad.Empty)
    }

    @Test
    fun noSongsAnywhereIsEmptyNotAnError() {
        assertTrue(load(FakeItunes({ listOf(collection(1)) })) is AlbumLoad.Empty)
    }

    @Test
    fun aRequestThatKeepsFailingIsReportedAsFailedSoRetryIsOffered() {
        val result = load(FakeItunes({ throw IOException("offline") }))
        result as AlbumLoad.Failed
        assertTrue(result.reason.contains("offline"))
    }
}
