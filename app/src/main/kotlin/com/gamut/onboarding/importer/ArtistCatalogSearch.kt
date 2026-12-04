package com.gamut.onboarding.importer

import com.gamut.core.model.Track
import com.gamut.core.model.TrackSource
import com.gamut.core.network.AppleLookupItem
import com.gamut.core.network.ItunesApi
import com.gamut.core.network.explicitFromApple
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ArtistCatalogSearch
    @Inject
    constructor(
        private val itunes: ItunesApi,
    ) {
        private val gate = Mutex()
        private val cache = ConcurrentHashMap<String, List<Track>>()

        fun reset() = cache.clear()

        suspend fun songsBy(artist: String): CatalogResult {
            val key = flat(artist)
            if (key.isEmpty()) return CatalogResult.Found(emptyList())
            cache[key]?.let { return CatalogResult.Found(it) }
            return gate.withLock {
                cache[key]?.let { return@withLock CatalogResult.Found(it) }
                try {
                    withTimeoutOrNull(TIMEOUT_MS) { load(artist, key) } ?: CatalogResult.Unavailable
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    CatalogResult.Unavailable
                }
            }
        }

        private suspend fun load(
            artist: String,
            key: String,
        ): CatalogResult {
            val artistId =
                itunes
                    .searchArtists(artist)
                    .results
                    .firstOrNull { it.artistId != null && flat(it.artistName.orEmpty()) == key }
                    ?.artistId
                    ?: return CatalogResult.Found(emptyList())

            val albumIds =
                itunes
                    .lookupAll(artistId.toString(), "album", 200)
                    .results
                    .filter { it.wrapperType == "collection" }
                    .mapNotNull { it.collectionId }
                    .take(MAX_ALBUMS)

            val rows = ArrayList<AppleLookupItem>()
            rows += itunes.lookupAll(artistId.toString(), "song", 200).results
            for (batch in albumIds.chunked(BATCH)) rows += itunes.lookupAll(batch.joinToString(","), "song", 200).results

            val tracks =
                rows
                    .filter { it.kind == "song" && it.trackName != null && it.artistId == artistId }
                    .distinctBy { it.trackId }
                    .map {
                        Track(
                            isrc = "apple:${it.trackId}",
                            title = it.trackName.orEmpty(),
                            artist = it.artistName.orEmpty(),
                            album = it.collectionName,
                            durationMs = it.trackTimeMillis ?: 0L,
                            albumArtUrl = it.artworkUrl100?.replace(Regex("/\\d+x\\d+bb\\."), "/600x600bb."),
                            source = TrackSource.ITUNES,
                            isExplicit = explicitFromApple(it.trackExplicitness),
                        )
                    }
            cache[key] = tracks
            return CatalogResult.Found(tracks)
        }

        private fun flat(name: String) = TrackMatcher.normalize(name).filter { it.isLetterOrDigit() }

        private companion object {
            const val TIMEOUT_MS = 40_000L
            const val MAX_ALBUMS = 120
            const val BATCH = 6
        }
    }
