package com.gamut.onboarding.importer

import com.gamut.core.model.Track
import com.gamut.core.model.TrackSource
import com.gamut.onboarding.ytmusic.YtMusicClient
import com.gamut.onboarding.ytmusic.YtMusicParser
import com.gamut.onboarding.ytmusic.YtSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YtMusicSongSearch
    @Inject
    constructor() {
        private val client =
            YtMusicClient(
                OkHttpClient
                    .Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .build(),
                YtSession.anonymous(),
            )
        private val answers = ConcurrentHashMap<String, List<Track>>()

        fun reset() = answers.clear()

        suspend fun search(query: String): CatalogResult {
            answers[query]?.let { return CatalogResult.Found(it) }
            return try {
                val hits = withContext(Dispatchers.IO) { YtMusicParser.parseSearchHits(client.search(query, SONGS_PARAMS)) }
                val tracks = hits.map { it.toTrack() }
                answers[query] = tracks
                CatalogResult.Found(tracks)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                CatalogResult.Unavailable
            }
        }

        private fun YtMusicParser.SearchHit.toTrack() =
            Track(
                isrc = "youtube:$videoId",
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs ?: 0L,
                albumArtUrl = coverUrl ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                source = TrackSource.YOUTUBE,
                youtubeVideoId = videoId,
                isExplicit = true.takeIf { isExplicit },
            )

        companion object {
            const val SONGS_PARAMS = "EgWKAQIIAWoMEA4QChADEAQQCRAF"
        }
    }
