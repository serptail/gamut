package com.gamut.core.database

import com.gamut.core.model.DownloadedTrack
import com.gamut.core.model.ResolutionMethod
import com.gamut.core.model.ResolvedSource
import com.gamut.core.model.Track
import com.gamut.core.model.TrackSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MappersTest {
    private val track =
        Track(
            isrc = "USUG11904206",
            musicBrainzId = "mbid-1",
            title = "Blinding Lights",
            artist = "The Weeknd",
            album = "After Hours",
            durationMs = 200_040L,
            albumArtUrl = "https://example.com/art.jpg",
            source = TrackSource.YOUTUBE,
            youtubeVideoId = "4NRXx6U8ABQ",
            isExplicit = false,
        )

    @Test
    fun aTrackSurvivesTheRoundTripThroughTheDatabase() {
        assertEquals(track, track.toEntity().toDomain())
    }

    @Test
    fun anUnknownExplicitFlagStaysUnknownInsteadOfBecomingClean() {
        val unknown = track.copy(isExplicit = null)

        assertNull(unknown.toEntity().toDomain().isExplicit)
    }

    @Test
    fun everyTrackSourceRoundTrips() {
        TrackSource.values().forEach { source ->
            assertEquals(source, track.copy(source = source).toEntity().toDomain().source)
        }
    }

    @Test
    fun anUnrecognisedTrackSourceFallsBackInsteadOfCrashing() {
        val entity = track.toEntity().copy(source = "SOME_REMOVED_SOURCE")

        assertEquals(TrackSource.MUSICBRAINZ, entity.toDomain().source)
    }

    @Test
    fun everyResolutionMethodRoundTrips() {
        ResolutionMethod.values().forEach { method ->
            val source = ResolvedSource("USUG11904206", "4NRXx6U8ABQ", method, 0.87f, 3)

            assertEquals(source, source.toEntity().toDomain())
        }
    }

    @Test
    fun anUnrecognisedResolutionMethodDoesNotCrashTheRead() {
        val entity = ResolvedSourceEntity("USUG11904206", "4NRXx6U8ABQ", "SOME_FUTURE_METHOD", 0.9f, 2)

        val domain = entity.toDomain()

        assertEquals("4NRXx6U8ABQ", domain.youtubeVideoId)
        assertEquals(0.9f, domain.confidenceScore)
        assertEquals(2, domain.verifiedCount)
        assertEquals(ResolutionMethod.HARD_FILTER, domain.resolutionMethod)
    }

    @Test
    fun aDownloadSurvivesTheRoundTrip() {
        val download = DownloadedTrack("USUG11904206", "/storage/emulated/0/Music/a.m4a", 1_700_000_000_000L, 5_242_880L)

        assertEquals(download, download.toEntity().toDomain())
    }
}
