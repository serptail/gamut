package com.gamut.feature.search

import com.gamut.core.model.Track
import com.gamut.core.network.DeezerAlbumDto
import com.gamut.core.network.DeezerArtistDto
import com.gamut.core.network.DeezerChartsApi
import com.gamut.core.network.DeezerPlaylistDto
import com.gamut.core.network.YoutubeCandidate
import com.gamut.core.network.YoutubeMusicSearchSource
import com.gamut.core.network.YoutubeVideoPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

internal const val SECTION_FIRST_PAGE = 12

internal const val SONG_FIRST_PAGE = 40

internal const val SEARCH_PAGE_SIZE = 25

@Singleton
class OverviewRepository
    @Inject
    constructor(
        private val catalog: DeezerChartsApi,
        private val youtube: YoutubeMusicSearchSource,
    ) {
        internal data class Extras(
            val artists: List<ArtistEntry> = emptyList(),
            val albums: List<AlbumEntry> = emptyList(),
            val playlists: List<PlaylistEntry> = emptyList(),
            val related: List<Track> = emptyList(),
            val videos: YoutubeVideoPage = YoutubeVideoPage(emptyList()),
            val done: Boolean = false,
        )

        internal class PageResult<T>(
            val items: List<T>,
            val rawCount: Int,
        )

        private class Cached(
            val value: Extras,
            val atMs: Long,
        )

        private val cache = ConcurrentHashMap<String, Cached>()

        fun clearCache() = cache.clear()

        internal fun extras(intent: QueryIntent): Flow<Extras> =
            channelFlow {
                if (intent.raw.isBlank()) {
                    send(Extras(done = true))
                    return@channelFlow
                }
                val key = intent.raw.lowercase()
                cache[key]?.takeIf { System.currentTimeMillis() - it.atMs < TTL_MS }?.let {
                    send(it.value)
                    return@channelFlow
                }

                val mutex = Mutex()
                var current = Extras()

                suspend fun update(block: (Extras) -> Extras) =
                    mutex.withLock {
                        current = block(current)
                        send(current)
                    }

                val artistText = intent.fields[Field.ARTIST] ?: intent.text
                val albumText = intent.fields[Field.ALBUM] ?: intent.text.ifBlank { intent.fields[Field.ARTIST].orEmpty() }
                val playlistText = intent.fields[Field.PLAYLIST] ?: intent.text
                val genre = intent.allGenres.firstOrNull()?.takeIf { intent.isTagOnly }
                val jobs = ArrayList<Job>()

                if (intent.scope != SearchScope.LYRICS && (!intent.isTagOnly || intent.wantsVideo)) {
                    jobs +=
                        launch {
                            val page = videosPage(intent, null) ?: return@launch
                            update { it.copy(videos = page) }
                        }
                }

                if (intent.scope != SearchScope.LYRICS) {
                    if (artistText.isNotBlank()) {
                        jobs +=
                            launch {
                                val rows = attempt { catalog.searchArtistsPage(artistText, SECTION_LIMIT, 0).data } ?: return@launch
                                update { it.copy(artists = rows.map { r -> r.toHit() }) }
                            }
                    } else if (genre?.deezerId != null) {
                        jobs +=
                            launch {
                                val rows = attempt { catalog.chartArtists(genre.deezerId, SECTION_LIMIT).data } ?: return@launch
                                update { it.copy(artists = rows.map { r -> r.toHit() }) }
                            }
                    }

                    if (albumText.isNotBlank()) {
                        jobs +=
                            launch {
                                val rows = attempt { catalog.searchAlbumsPage(albumText, SECTION_LIMIT, 0).data } ?: return@launch
                                update { it.copy(albums = rows.mapNotNull { r -> r.toHit() }) }
                            }
                    } else if (genre?.deezerId != null) {
                        jobs +=
                            launch {
                                val rows = attempt { catalog.chartAlbums(genre.deezerId, SECTION_LIMIT).data } ?: return@launch
                                update { it.copy(albums = rows.mapNotNull { r -> r.toHit() }) }
                            }
                    }

                    jobs +=
                        launch {
                            val terms = playlistTerms(intent, playlistText)
                            val found = LinkedHashMap<Long, PlaylistEntry>()
                            for (term in terms) {
                                val rows = attempt { catalog.searchPlaylistsPage(term, SECTION_LIMIT, 0).data } ?: continue
                                rows.mapNotNull { r -> r.toHit() }.forEach { found.putIfAbsent(it.id, it) }
                                update { it.copy(playlists = found.values.toList()) }
                            }
                            if (intent.isTagOnly && intent.vibes.isNotEmpty()) {
                                val best = OverviewRanker.rankPlaylists(intent, found.values.toList()).firstOrNull() ?: return@launch
                                val tracks = attempt { catalog.playlistTracks(best.id, RELATED_LIMIT).data } ?: return@launch
                                update { it.copy(related = it.related + tracks.map { t -> t.toDomain() }) }
                            }
                        }
                }

                if (genre?.deezerId != null) {
                    jobs +=
                        launch {
                            val tracks = attempt { catalog.chartTracks(genre.deezerId, RELATED_LIMIT).data } ?: return@launch
                            update { it.copy(related = it.related + tracks.map { t -> t.toDomain() }) }
                        }
                }

                jobs.joinAll()
                mutex.withLock {
                    current = current.copy(done = true)
                    send(current)
                    val anything = current.artists.isNotEmpty() || current.albums.isNotEmpty() || current.playlists.isNotEmpty() ||
                            current.videos.items.isNotEmpty()
                    if (anything) {
                        if (cache.size >= MAX_CACHE) cache.clear()
                        cache[key] = Cached(current, System.currentTimeMillis())
                    }
                }
            }

        private fun playlistTerms(
            intent: QueryIntent,
            text: String,
        ): List<String> {
            val terms = LinkedHashSet<String>()
            if (text.isNotBlank()) terms += text
            intent.vibes.forEach { v -> terms += v.expansions.take(2) }
            intent.genres.forEach { g -> terms += "${g.label} hits" }
            if (intent.vibes.isEmpty() && intent.genres.isEmpty()) {
                intent.softVibes.firstOrNull()?.let { terms += "${text.ifBlank { intent.raw }} ${it.label}".trim() }
            }
            return terms.take(3)
        }

        internal fun pagedText(intent: QueryIntent): String =
            intent.searchText.ifBlank {
                intent.allVibes.firstOrNull()?.expansions?.firstOrNull()
                    ?: intent.allGenres.firstOrNull()?.label
                    ?: intent.raw
            }

        internal suspend fun artistsPage(
            intent: QueryIntent,
            index: Int,
            limit: Int = PAGE_LIMIT,
        ): PageResult<ArtistEntry>? {
            val q = intent.fields[Field.ARTIST] ?: pagedText(intent)
            val rows = attempt { catalog.searchArtistsPage(q, limit, index).data } ?: return null
            return PageResult(rows.map { it.toHit() }, rows.size)
        }

        internal suspend fun albumsPage(
            intent: QueryIntent,
            index: Int,
            limit: Int = PAGE_LIMIT,
        ): PageResult<AlbumEntry>? {
            val q = intent.fields[Field.ALBUM] ?: pagedText(intent)
            val rows = attempt { catalog.searchAlbumsPage(q, limit, index).data } ?: return null
            return PageResult(rows.mapNotNull { it.toHit() }, rows.size)
        }

        internal suspend fun playlistsPage(
            intent: QueryIntent,
            index: Int,
            limit: Int = PAGE_LIMIT,
        ): PageResult<PlaylistEntry>? {
            val q = intent.fields[Field.PLAYLIST] ?: pagedText(intent)
            val rows = attempt { catalog.searchPlaylistsPage(q, limit, index).data } ?: return null
            return PageResult(rows.mapNotNull { it.toHit() }, rows.size)
        }

        internal suspend fun videosPage(
            intent: QueryIntent,
            page: Any?,
        ): YoutubeVideoPage? =
            attempt(VIDEO_TIMEOUT_MS) { youtube.musicVideos(pagedText(intent), page) }

        internal suspend fun videosFor(query: String): List<YoutubeCandidate> =
            attempt(VIDEO_TIMEOUT_MS) { youtube.musicVideos(query) }?.items.orEmpty()

        internal suspend fun songsPage(
            intent: QueryIntent,
            index: Int,
            limit: Int = PAGE_LIMIT,
        ): PageResult<Track>? {
            val response = attempt { catalog.searchTracksPage(pagedText(intent), limit, index) } ?: return null
            if (response.data.isEmpty() && response.error != null) return null
            return PageResult(response.data.map { it.toDomain() }, response.data.size)
        }

        internal suspend fun playlistTracksPage(
            id: Long,
            index: Int,
            limit: Int = PLAYLIST_PAGE,
        ): PageResult<Track>? {
            val response = attempt { catalog.playlistTracksPage(id, limit, index) } ?: return null
            if (response.data.isEmpty() && response.error != null) return null
            return PageResult(response.data.map { it.toDomain() }, response.data.size)
        }

        private suspend inline fun <T> attempt(
            timeoutMs: Long = TIMEOUT_MS,
            crossinline block: suspend () -> T,
        ): T? =
            try {
                withTimeoutOrNull(timeoutMs) { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

        private companion object {
            const val SECTION_LIMIT = SECTION_FIRST_PAGE
            const val RELATED_LIMIT = 40
            const val PAGE_LIMIT = SEARCH_PAGE_SIZE
            const val TIMEOUT_MS = 4_000L
            const val VIDEO_TIMEOUT_MS = 6_000L
            const val TTL_MS = 10 * 60 * 1_000L
            const val MAX_CACHE = 40
        }
    }

private fun DeezerArtistDto.toHit() = ArtistEntry(id = id, name = name, imageUrl = pictureBig ?: pictureXl, fans = fanCount ?: 0L)

private fun DeezerAlbumDto.toHit(): AlbumEntry? {
    val name = title?.takeIf { it.isNotBlank() } ?: return null
    return AlbumEntry(
        id = id,
        title = name,
        artist = artist?.name.orEmpty(),
        imageUrl = coverBig ?: coverXl,
        year = releaseDate?.take(4)?.takeIf { it.length == 4 },
        kind = recordType,
    )
}

private fun DeezerPlaylistDto.toHit(): PlaylistEntry? {
    val name = title?.takeIf { it.isNotBlank() } ?: return null
    return PlaylistEntry(id = id, title = name, imageUrl = pictureBig ?: pictureXl, trackCount = trackCount)
}
