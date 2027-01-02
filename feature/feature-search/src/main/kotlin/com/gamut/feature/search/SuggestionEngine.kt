package com.gamut.feature.search

import com.gamut.core.common.TrackIdentity
import com.gamut.core.network.DeezerChartsApi
import com.gamut.core.network.YtmSuggestions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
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

@Singleton
class SuggestionEngine
    @Inject
    constructor(
        private val completions: SearchSuggestionsRepository,
        private val catalog: DeezerChartsApi,
        private val local: LocalIndex,
    ) {
        private class Cached(
            val values: List<Suggestion>,
            val atMs: Long,
        )

        private val cache = ConcurrentHashMap<String, Cached>()

        @Volatile private var lastFound: List<Suggestion> = emptyList()

        fun stream(typed: String): Flow<RemoteSuggestions> =
            channelFlow {
                val input = SuggestionRanker.effectiveText(typed).orEmpty().trim()
                val key = TrackIdentity.fold(input)
                if (key.isEmpty() || SuggestionPolicy.budget(input, submitted = false).hidden) {
                    send(RemoteSuggestions())
                    return@channelFlow
                }
                val mine = local.matching(input)
                val carried = stillFitting(input)
                var current = RemoteSuggestions(completions.localFor(input), mine + carried, settled = false)
                send(current)
                if (!known(key)) delay(PAUSE_MS)

                val mutex = Mutex()
                var deezer: List<Suggestion> = emptyList()
                var youtube: List<Suggestion> = emptyList()

                suspend fun update(block: (RemoteSuggestions) -> RemoteSuggestions) =
                    mutex.withLock {
                        current = block(current)
                        send(current)
                    }

                joinAll(
                    launch {
                        val fetched = completions.fetch(input) ?: return@launch
                        update {
                            youtube = fetched.toEntities()
                            it.copy(completions = fetched.completions, entities = mine + deezer + youtube + carried)
                        }
                    },
                    launch {
                        val found = entities(input) ?: return@launch
                        update {
                            deezer = found
                            it.copy(entities = mine + deezer + youtube + carried)
                        }
                    },
                )
                val answered = deezer.isNotEmpty() || youtube.isNotEmpty()
                if (answered) lastFound = deezer + youtube
                update { it.copy(entities = mine + deezer + youtube + if (answered) emptyList() else carried, settled = true) }
            }

        private fun known(key: String): Boolean = cache[key]?.let { System.currentTimeMillis() - it.atMs < TTL_MS } == true

        private fun stillFitting(input: String): List<Suggestion> {
            val typed = SearchKey(input)
            return lastFound.filter { s ->
                when (s) {
                    is Suggestion.Artist -> Relevance.of(typed, SearchKey(s.name)) >= FITS
                    is Suggestion.Song -> Relevance.of(typed, SearchKey(s.searchText)) >= FITS
                    is Suggestion.Album -> Relevance.of(typed, SearchKey(s.searchText)) >= FITS
                    is Suggestion.Video -> Relevance.of(typed, SearchKey("${s.title} ${s.artist}")) >= FITS
                    is Suggestion.Text, is Suggestion.Tag -> false
                }
            }
        }

        private fun YtmSuggestions.toEntities(): List<Suggestion> =
            artists.map { Suggestion.Artist(it.name, it.imageUrl, artistId = -1L, fans = 0L, followed = false, fromYoutube = true) } +
                songs.map {
                    Suggestion.Song(
                        title = it.title,
                        artist = it.artist,
                        imageUrl = it.imageUrl,
                        rank = 0L,
                        explicit = it.explicit,
                        fromYoutube = true,
                        videoId = it.videoId,
                    )
                } +
                albums.map { Suggestion.Album(it.title, it.artist, it.imageUrl, albumId = -1L, fromYoutube = true) } +
                videos.mapNotNull { v ->
                    val parts = VideoTitles.read(v.title, v.artist)
                    if (parts.artist.isBlank()) null else Suggestion.Video(v.videoId, parts.title, parts.artist, v.plays.orEmpty())
                }

        private suspend fun entities(input: String): List<Suggestion>? {
            val key = TrackIdentity.fold(input)
            if (key.length < MIN_CATALOG_CHARS) return emptyList()
            cache[key]?.takeIf { System.currentTimeMillis() - it.atMs < TTL_MS }?.let { return it.values }
            val out =
                withTimeoutOrNull(TIMEOUT_MS) {
                    coroutineScope {
                        val artists = async { attempt { catalog.searchArtists(input, ARTIST_LIMIT).data } }
                        val songs = async { attempt { catalog.searchTracks(input, SONG_LIMIT).data } }
                        val albums = async { attempt { catalog.searchAlbums(input, ALBUM_LIMIT).data } }
                        val a = artists.await()
                        val s = songs.await()
                        val b = albums.await()
                        if (a == null && s == null && b == null) return@coroutineScope null
                        buildList<Suggestion> {
                            a.orEmpty().forEach {
                                add(
                                    Suggestion.Artist(
                                        name = it.name,
                                        imageUrl = it.pictureBig ?: it.pictureXl,
                                        artistId = it.id,
                                        fans = it.fanCount ?: 0L,
                                        followed = false,
                                    ),
                                )
                            }
                            s.orEmpty().forEach {
                                add(
                                    Suggestion.Song(
                                        title = it.titleShort?.takeIf { t -> t.isNotBlank() } ?: it.title,
                                        artist = it.artist.name,
                                        imageUrl = it.album.coverBig ?: it.album.coverXl,
                                        rank = it.rank,
                                        explicit = it.explicitLyrics == true,
                                    ),
                                )
                            }
                            b.orEmpty().forEach {
                                val title = it.title ?: return@forEach
                                add(
                                    Suggestion.Album(
                                        title = title,
                                        artist = it.artist?.name.orEmpty(),
                                        imageUrl = it.coverBig ?: it.coverXl,
                                        albumId = it.id,
                                    ),
                                )
                            }
                        }
                    }
                } ?: return null
            if (cache.size >= MAX_ENTRIES) cache.clear()
            cache[key] = Cached(out, System.currentTimeMillis())
            return out
        }

        private suspend inline fun <T> attempt(block: () -> T): T? =
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

        private companion object {
            const val PAUSE_MS = 130L
            const val FITS = 65
            const val MIN_CATALOG_CHARS = 2
            const val TIMEOUT_MS = 2_500L
            const val TTL_MS = 5 * 60 * 1_000L
            const val MAX_ENTRIES = 80
            const val ARTIST_LIMIT = 5
            const val SONG_LIMIT = 6
            const val ALBUM_LIMIT = 4
        }
    }
