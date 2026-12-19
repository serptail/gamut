package com.gamut.feature.search

import android.util.Log
import com.gamut.core.common.TrackIdentity
import com.gamut.core.model.Track
import com.gamut.core.model.TrackSource
import com.gamut.core.network.ItunesApi
import com.gamut.core.network.NetworkDiagnostics
import com.gamut.core.network.AppleLookupItem
import com.gamut.core.network.YoutubeCandidate
import com.gamut.core.network.YoutubeMusicSearchSource
import com.gamut.core.network.explicitFromApple
import com.gamut.core.network.isValidYoutubeVideoId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** What happened when an album was opened. The album screen shows a different message for each. */
sealed interface AlbumLoad {
    /** [source] says where the songs came from: "apple", "apple-edition", "youtube", "deezer" or "cache". */
    class Loaded(
        val album: AlbumDetails,
        val source: String,
    ) : AlbumLoad

    /** The catalog lists this album but no source has songs for it. Trying again will not help. */
    object Empty : AlbumLoad

    /** A request failed or timed out. Trying again may help. [reason] is for logs. */
    class Failed(
        val reason: String,
    ) : AlbumLoad
}

/**
 * Finds the songs of an album, trying in turn:
 *
 * 1. the album's own catalog (Apple, or Deezer for feed albums), with one retry, because a failed request used to be
 *    indistinguishable from an empty album;
 * 2. the same album in other Apple storefronts (the default lookup answers from the US catalog only), then another
 *    edition of it: the artist page lists the newest edition of each title, which can be a pre-order, a video-only
 *    release or a region-restricted ID with no songs;
 * 3. the album on YouTube Music, whose tracks play directly (the way other YouTube Music clients open an album).
 *
 * Albums that came from YouTube Music in the first place (ids starting with [YOUTUBE_ALBUM_PREFIX]) skip straight to 3.
 *
 * Every step is logged under the tag "GamutAlbum" (`adb logcat -s GamutAlbum`), and request failures also go to
 * [NetworkDiagnostics] so they show up with the other network problems.
 */
@Singleton
class AlbumLoader
    @Inject
    constructor(
        private val itunes: ItunesApi,
        private val youtube: YoutubeMusicSearchSource,
    ) {
        suspend fun load(
            item: DiscoverItem,
            deezer: suspend (DiscoverItem) -> AlbumDetails?,
        ): AlbumLoad {
            val result =
                withTimeoutOrNull(TOTAL_TIMEOUT_MS) { loadInner(item, deezer) }
                    ?: AlbumLoad.Failed("timed out after ${TOTAL_TIMEOUT_MS / 1_000}s")
            note("album ${item.id} \"${item.title}\" -> ${describe(result)}")
            return result
        }

        private suspend fun loadInner(
            item: DiscoverItem,
            deezer: suspend (DiscoverItem) -> AlbumDetails?,
        ): AlbumLoad {
            val problems = mutableListOf<String>()
            // True once a request failed (as opposed to answering "no songs"), so the screen offers Retry.
            var requestFailed = false
            var artist = item.subtitle.takeUnless { it.isBlank() || AlbumMatch.isYear(it) }.orEmpty()
            var title = item.title

            when {
                item.id.startsWith(FeedRepository.DEEZER_ALBUM_PREFIX) -> {
                    val found =
                        try {
                            deezer(item)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            report("album-deezer", "api.deezer.com", e)
                            problems += "deezer: ${describe(e)}"
                            null
                        }
                    if (found != null) return AlbumLoad.Loaded(found, "deezer")
                    // The Deezer loader swallows its own errors, so an empty answer could also be a failed request.
                    requestFailed = true
                    problems += "deezer: no tracks"
                }

                item.id.startsWith(YOUTUBE_ALBUM_PREFIX) -> {
                    val candidates = youtubePlaylist(YoutubeAlbums.playlistUrl(item.id), problems, tries = 2)
                    if (candidates.isNotEmpty()) {
                        return AlbumLoad.Loaded(buildYoutube(item, title, artist, item.imageUrl.ifBlank { null }, candidates), "youtube")
                    }
                    return AlbumLoad.Failed(problems.joinToString("; ").ifBlank { "youtube playlist returned no tracks" })
                }

                item.id.startsWith(APPLE_PREFIX) -> {
                    val id = item.id.removePrefix(APPLE_PREFIX).toLongOrNull()
                    if (id == null) return AlbumLoad.Failed("unreadable album id ${item.id}")
                    val first = lookupWithRetry(id)
                    first.artist?.takeIf { it.isNotBlank() }?.let { artist = it }
                    first.title?.takeIf { it.isNotBlank() }?.let { title = it }
                    if (first.songs.isNotEmpty()) return AlbumLoad.Loaded(buildApple(item, first, artist), "apple")

                    if (first.error != null) {
                        requestFailed = true
                        problems += "apple $id: ${first.error}"
                    } else {
                        problems += "apple $id: ${if (first.found) "album has no songs" else "album not in catalog"}"
                        // Only a clean answer is worth trying elsewhere; an error would just repeat.
                        storefrontFallback(id, problems)?.let { (lookup, country) ->
                            note("album ${item.id}: found in the $country storefront")
                            return AlbumLoad.Loaded(buildApple(item, lookup, artist), "apple-$country")
                        }
                        editionFallback(id, title, artist, problems)?.let { (lookup, editionId) ->
                            note("album ${item.id}: using edition $editionId")
                            return AlbumLoad.Loaded(buildApple(item, lookup, artist), "apple-edition")
                        }
                    }
                }

                else -> return AlbumLoad.Failed("unsupported album id ${item.id}")
            }

            val fromYoutube = youtubeFallback(item, title, artist, problems)
            if (fromYoutube != null) return AlbumLoad.Loaded(fromYoutube, "youtube")

            note("album ${item.id}: no songs anywhere (${problems.joinToString("; ")})")
            return if (requestFailed) AlbumLoad.Failed(problems.joinToString("; ")) else AlbumLoad.Empty
        }

        // Apple ------------------------------------------------------------------------------------------------

        private class AppleLookup(
            val songs: List<AppleLookupItem> = emptyList(),
            val artist: String? = null,
            val title: String? = null,
            /** The catalog returned the album itself, even if it listed no songs for it. */
            val found: Boolean = false,
            val error: String? = null,
        )

        private suspend fun lookupWithRetry(id: Long): AppleLookup {
            var last = AppleLookup()
            repeat(2) { attempt ->
                last = lookupOnce(id, if (attempt == 0) FIRST_TRY_MS else RETRY_MS)
                if (last.songs.isNotEmpty()) return last
                if (attempt == 0) {
                    note("apple $id: first try gave ${last.error ?: if (last.found) "no songs" else "nothing"}, retrying")
                    delay(RETRY_DELAY_MS)
                }
            }
            return last
        }

        private suspend fun lookupOnce(
            id: Long,
            timeoutMs: Long,
            country: String = "US",
        ): AppleLookup {
            val rows: List<AppleLookupItem>? =
                try {
                    withTimeoutOrNull(timeoutMs) { itunes.lookupAll(id.toString(), "song", 200, country).results }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    report("album-apple", "itunes.apple.com", e)
                    return AppleLookup(error = describe(e))
                }
            if (rows == null) return AppleLookup(error = "timeout after ${timeoutMs}ms")
            val collection = rows.firstOrNull { it.wrapperType == "collection" }
            return AppleLookup(
                songs = rows.filter { it.kind == "song" && it.trackName != null },
                artist = collection?.artistName,
                title = collection?.collectionName,
                found = collection != null,
            )
        }

        /** An album can be listed in the US catalog without songs and have them in another storefront. */
        private suspend fun storefrontFallback(
            id: Long,
            problems: MutableList<String>,
        ): Pair<AppleLookup, String>? {
            for (country in otherStorefronts()) {
                val lookup = lookupOnce(id, RETRY_MS, country)
                if (lookup.songs.isNotEmpty()) return lookup to country
                problems += "apple $id in $country: ${lookup.error ?: if (lookup.found) "no songs" else "not in catalog"}"
            }
            return null
        }

        private fun otherStorefronts(): List<String> {
            val device = Locale.getDefault().country.uppercase(Locale.ROOT)
            return listOfNotNull(device.takeIf { it.length == 2 && it != "US" }, "GB").distinct().take(2)
        }

        private suspend fun editionFallback(
            id: Long,
            title: String,
            artist: String,
            problems: MutableList<String>,
        ): Pair<AppleLookup, Long>? {
            if (artist.isBlank()) return null
            val hits =
                attempt(SEARCH_MS, "album-edition", "itunes.apple.com", "edition search", problems) {
                    itunes.searchArtists("$artist $title", entity = "album", limit = 15).results
                }.orEmpty()
            val editions =
                hits
                    .filter { it.wrapperType == "collection" && it.collectionId != null && it.collectionId != id }
                    .filter { AlbumMatch.sameAlbum(it.collectionName.orEmpty(), title) && AlbumMatch.sameArtist(it.artistName.orEmpty(), artist) }
                    .mapNotNull { it.collectionId }
                    .distinct()
                    .take(MAX_EDITIONS)
            problems += "editions of \"$title\": ${editions.size} candidate(s)"
            for (editionId in editions) {
                val lookup = lookupOnce(editionId, RETRY_MS)
                if (lookup.songs.isNotEmpty()) return lookup to editionId
            }
            return null
        }

        private fun buildApple(
            item: DiscoverItem,
            lookup: AppleLookup,
            artist: String,
        ): AlbumDetails {
            val title = item.title.ifBlank { lookup.title.orEmpty() }
            val cover = item.imageUrl.ifBlank { null }
            val tracks =
                lookup.songs.map {
                    Track(
                        isrc = "apple:${it.trackId}",
                        title = it.trackName.orEmpty(),
                        artist = it.artistName ?: artist,
                        album = title,
                        durationMs = it.trackTimeMillis ?: 0L,
                        albumArtUrl = cover ?: it.artworkUrl100?.replace("100x100", "600x600"),
                        source = TrackSource.ITUNES,
                        isExplicit = explicitFromApple(it.trackExplicitness),
                    )
                }
            return AlbumDetails(item.id, title, tracks.first().artist.ifBlank { artist }, cover, tracks)
        }

        // YouTube Music ------------------------------------------------------------------------------------------

        private suspend fun youtubeFallback(
            item: DiscoverItem,
            title: String,
            artist: String,
            problems: MutableList<String>,
        ): AlbumDetails? {
            if (title.isBlank() || artist.isBlank()) {
                problems += "youtube: skipped, album title or artist unknown"
                return null
            }
            val hits =
                attempt(YT_SEARCH_MS, "album-youtube", "music.youtube.com", "youtube search", problems) {
                    youtube.searchAlbums("$artist $title")
                }.orEmpty()
            val hit = hits.firstOrNull { AlbumMatch.sameAlbum(it.name, title) && AlbumMatch.sameArtist(it.artist, artist) }
            if (hit == null) {
                problems += "youtube: no matching album among ${hits.size} result(s)"
                return null
            }
            val candidates = youtubePlaylist(hit.playlistUrl, problems, tries = 1)
            if (candidates.isEmpty()) return null
            return buildYoutube(item, title, artist, item.imageUrl.ifBlank { null } ?: hit.thumbnailUrl, candidates)
        }

        private suspend fun youtubePlaylist(
            playlistUrl: String,
            problems: MutableList<String>,
            tries: Int,
        ): List<YoutubeCandidate> {
            repeat(tries) { n ->
                val found =
                    attempt(YT_TRACKS_MS, "album-youtube", "www.youtube.com", "youtube tracks", problems) {
                        youtube.albumTracks(playlistUrl)
                    }.orEmpty()
                        .filter { isValidYoutubeVideoId(it.videoId) }
                        .distinctBy { it.videoId }
                if (found.isNotEmpty()) return found
                if (n < tries - 1) delay(RETRY_DELAY_MS)
            }
            problems += "youtube: playlist $playlistUrl returned no tracks"
            return emptyList()
        }

        private fun buildYoutube(
            item: DiscoverItem,
            title: String,
            artist: String,
            cover: String?,
            candidates: List<YoutubeCandidate>,
        ): AlbumDetails = AlbumDetails(item.id, title.ifBlank { item.title }, artist, cover, candidates.map { it.toTrack(title, artist, cover) })

        private fun YoutubeCandidate.toTrack(
            album: String,
            albumArtist: String,
            cover: String?,
        ): Track {
            val artist = channelName.removeSuffix(" - Topic").trim().ifBlank { albumArtist }
            return Track(
                isrc = "youtube:$videoId",
                title = TrackIdentity.displayTitle(title, artist),
                artist = artist,
                album = album,
                durationMs = durationMs,
                albumArtUrl = cover ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                source = TrackSource.YOUTUBE,
                youtubeVideoId = videoId,
            )
        }

        /** Runs one network step with a timeout. A failure or timeout is logged and noted in [problems], and gives null. */
        private suspend fun <T> attempt(
            timeoutMs: Long,
            stage: String,
            host: String,
            label: String,
            problems: MutableList<String>,
            block: suspend () -> T,
        ): T? {
            val result =
                try {
                    withTimeoutOrNull(timeoutMs) { block() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    report(stage, host, e)
                    problems += "$label: ${describe(e)}"
                    return null
                }
            if (result == null) problems += "$label: timed out after ${timeoutMs}ms"
            return result
        }

        // Logging ------------------------------------------------------------------------------------------------

        private fun describe(result: AlbumLoad): String =
            when (result) {
                is AlbumLoad.Loaded -> "loaded ${result.album.tracks.size} tracks from ${result.source}"
                AlbumLoad.Empty -> "empty (no songs at any source)"
                is AlbumLoad.Failed -> "failed: ${result.reason}"
            }

        private fun describe(e: Exception): String = "${e::class.java.simpleName}: ${e.message.orEmpty()}".trim()

        /** Logging must never break loading; android.util.Log is also not available in plain unit tests. */
        private fun note(message: String) {
            try {
                Log.i(TAG, message)
            } catch (_: Throwable) {
            }
        }

        private fun report(
            stage: String,
            host: String,
            e: Exception,
        ) {
            try {
                NetworkDiagnostics.record(stage, host, e)
            } catch (_: Throwable) {
            }
        }

        private companion object {
            const val TAG = "GamutAlbum"
            const val APPLE_PREFIX = "apple-album:"
            const val FIRST_TRY_MS = 8_000L
            const val RETRY_MS = 10_000L
            const val RETRY_DELAY_MS = 600L
            const val SEARCH_MS = 8_000L
            const val YT_SEARCH_MS = 10_000L
            const val YT_TRACKS_MS = 15_000L
            const val MAX_EDITIONS = 3
            const val TOTAL_TIMEOUT_MS = 55_000L
        }
    }
