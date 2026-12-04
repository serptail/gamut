package com.gamut.onboarding.importer

import com.gamut.core.model.Track
import com.gamut.feature.search.SearchRepository
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

sealed interface Resolution {
    data class Matched(
        val track: Track,
        val how: Match,
    ) : Resolution

    data object NotFound : Resolution

    data object CouldntCheck : Resolution

    enum class Match { Exact, ByTitleAndLength, Wider }
}

@Singleton
class TrackResolver
    @Inject
    constructor(
        private val catalog: ImportCatalog,
        private val search: SearchRepository,
    ) {
        private val answers = ConcurrentHashMap<String, List<Track>>()

        fun reset() = answers.clear()

        suspend fun resolve(wanted: ImportTrack): Resolution {
            val target = targetOf(wanted)
            val queries = queriesFor(wanted, target)
            if (queries.isEmpty()) return Resolution.NotFound

            val pool = LinkedHashMap<String, Track>()
            var failed = false
            for (query in queries) {
                when (val result = lookup(query)) {
                    is CatalogResult.Found -> result.tracks.forEach { pool.putIfAbsent(it.isrc, it) }
                    CatalogResult.Unavailable -> failed = true
                }
                pick(pool.values.toList(), target)?.let { return Resolution.Matched(it.first, it.second) }
            }

            for (query in queries.filterNot { it.contains(FIELD_SEARCH_MARK) }.take(WIDER_QUERIES)) {
                val wider = widerSearch(query)
                if (wider == null) {
                    failed = true
                    continue
                }
                pick(wider, target)?.let { return Resolution.Matched(it.first, Resolution.Match.Wider) }
            }
            return if (failed) Resolution.CouldntCheck else Resolution.NotFound
        }

        private suspend fun lookup(query: String): CatalogResult {
            answers[query]?.let { return CatalogResult.Found(it) }
            val result = catalog.search(query)
            if (result is CatalogResult.Found) answers[query] = result.tracks
            return result
        }

        private suspend fun widerSearch(query: String): List<Track>? {
            var latest: List<Track>? = null
            withTimeoutOrNull(WIDER_TIMEOUT_MS) {
                search.search(query).collect { latest = it.tracks }
            }
            return latest
        }

        private fun pick(
            tracks: List<Track>,
            target: TrackMatcher.Target,
        ): Pair<Track, Resolution.Match>? {
            if (tracks.isEmpty()) return null
            val rows = tracks.map { MatchSong(it.title, it.artist, durationText(it.durationMs), albumName = it.album) }
            TrackMatcher.best(rows, target)?.let { hit ->
                return tracks[rows.indexOfFirst { it === hit }] to Resolution.Match.Exact
            }
            TrackMatcher.bestByTitleAndLength(rows, target)?.let { hit ->
                return tracks[rows.indexOfFirst { it === hit }] to Resolution.Match.ByTitleAndLength
            }
            return null
        }

        private fun targetOf(wanted: ImportTrack) =
            TrackMatcher.Target(
                title = wanted.title,
                artist = wanted.artist,
                durationSec = wanted.durationMs?.takeIf { it > 0 }?.div(1000)?.toInt(),
                album = wanted.album,
            )

        private fun queriesFor(
            wanted: ImportTrack,
            target: TrackMatcher.Target,
        ): List<String> {
            val title = TrackMatching.cleanTitle(wanted.title).replace("\"", " ").trim()
            if (title.isBlank()) return emptyList()
            val artist = leadArtist(wanted.artist)
            val scriptVariants = TrackMatcher.queries(target).drop(if (TrackMatcher.primaryArtist(target.artist).isBlank()) 1 else 2)
            return buildList {
                if (artist.isNotBlank()) add("track:\"$title\" artist:\"$artist\"")
                if (artist.isNotBlank()) add("$title $artist")
                add(title)
                addAll(scriptVariants)
            }.map { it.trim().take(MAX_QUERY) }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        }

        private fun leadArtist(artist: String): String =
            artist
                .split(ARTIST_SPLIT)
                .firstOrNull()
                .orEmpty()
                .replace("\"", " ")
                .trim()

        private fun durationText(ms: Long): String? {
            if (ms <= 0) return null
            val seconds = ms / 1000
            return "%d:%02d".format(seconds / 60, seconds % 60)
        }

        private companion object {
            const val FIELD_SEARCH_MARK = "track:\""
            const val MAX_QUERY = 120
            const val WIDER_QUERIES = 2
            const val WIDER_TIMEOUT_MS = 12_000L
            val ARTIST_SPLIT = Regex("""\s*(?:[,;&/]|\s(?:feat\.?|ft\.?|with|x)\s)\s*""", RegexOption.IGNORE_CASE)
        }
    }
