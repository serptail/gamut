package com.gamut.onboarding.importer

import android.util.Log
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
        private val ytMusic: YtMusicSongSearch,
        private val artistCatalog: ArtistCatalogSearch,
    ) {
        private val answers = ConcurrentHashMap<String, List<Track>>()

        fun reset() {
            answers.clear()
            ytMusic.reset()
            artistCatalog.reset()
        }

        suspend fun resolve(wanted: ImportTrack): Resolution {
            val target = targetOf(wanted)
            val queries = queriesFor(wanted, target)
            if (queries.isEmpty()) return Resolution.NotFound

            val pool = LinkedHashMap<String, Track>()
            val seenWider = LinkedHashMap<String, Track>()
            var failed = false
            for (query in queries) {
                when (val result = lookup(query)) {
                    is CatalogResult.Found -> result.tracks.forEach { pool.putIfAbsent(it.isrc, it) }
                    CatalogResult.Unavailable -> failed = true
                }
                pick(pool.values.toList(), target)?.let { return Resolution.Matched(it.first, it.second) }
            }

            val plain = queries.filterNot { it.contains(FIELD_SEARCH_MARK) }
            for (query in plain.take(WIDER_QUERIES)) {
                when (val result = ytMusic.search(query)) {
                    is CatalogResult.Found -> result.tracks.forEach { pool.putIfAbsent(it.isrc, it) }
                    CatalogResult.Unavailable -> failed = true
                }
                pick(pool.values.toList(), target)?.let { return Resolution.Matched(it.first, it.second) }
            }

            leadArtist(wanted.artist).takeIf { it.isNotBlank() }?.let { lead ->
                when (val result = artistCatalog.songsBy(lead)) {
                    is CatalogResult.Found -> {
                        result.tracks.forEach { pool.putIfAbsent(it.isrc, it) }
                        pick(result.tracks, target)?.let { return Resolution.Matched(it.first, it.second) }
                    }

                    CatalogResult.Unavailable -> failed = true
                }
            }

            for (query in plain.take(WIDER_QUERIES)) {
                var answered = false
                for (attempt in 0 until WIDER_ATTEMPTS) {
                    if (attempt > 0) search.clearCache()
                    val outcome = widerSearch(query, target)
                    outcome.seen.forEach { seenWider.putIfAbsent(it.isrc, it) }
                    outcome.match?.let { return Resolution.Matched(it, Resolution.Match.Wider) }
                    if (outcome.complete) {
                        answered = true
                        break
                    }
                }
                if (!answered) failed = true
            }
            val everything = pool.values.toList() + seenWider.values
            rescue(wanted, everything)?.let { return Resolution.Matched(it, Resolution.Match.ByTitleAndLength) }
            if (!failed) logMiss(wanted, queries, pool.values, seenWider.values)
            return if (failed) Resolution.CouldntCheck else Resolution.NotFound
        }

        private fun rescue(
            wanted: ImportTrack,
            candidates: List<Track>,
        ): Track? {
            val length = wanted.durationMs?.takeIf { it > 0 }?.div(1000) ?: return null
            fun close(
                t: Track,
                tolerance: Int,
            ) = t.durationMs > 0 && kotlin.math.abs(t.durationMs / 1000 - length) <= tolerance

            swappedParts(wanted.title)?.let { (outer, inner) ->
                candidates
                    .filter { flat(it.title) == flat(inner) && TrackMatcher.sharesArtist(outer, it.artist) && close(it, SWAPPED_TOLERANCE_SEC) }
                    .minByOrNull { kotlin.math.abs(it.durationMs / 1000 - length) }
                    ?.let { return it }
            }
            if (wanted.title.contains('*')) {
                val pattern = censoredPattern(wanted.title) ?: return null
                return candidates
                    .filter {
                        pattern.matches(TrackMatcher.normalize(TrackMatching.cleanTitle(it.title))) &&
                            TrackMatcher.sharesArtist(wanted.artist, it.artist) && close(it, CENSORED_TOLERANCE_SEC)
                    }.minByOrNull { kotlin.math.abs(it.durationMs / 1000 - length) }
            }
            return null
        }

        private fun flat(text: String) = TrackMatcher.normalize(text).filter { it.isLetterOrDigit() }

        private fun swappedParts(title: String): Pair<String, String>? {
            val m = SWAPPED.matchEntire(title.trim()) ?: return null
            val (outer, inner) = m.destructured
            if (VERSION_TAG.containsMatchIn(inner) || outer.isBlank() || inner.isBlank()) return null
            return outer.trim() to inner.trim()
        }

        private fun censoredPattern(title: String): Regex? {
            val text = TrackMatcher.normalize(TrackMatching.cleanTitle(title)).trim()
            if (text.replace("*", "").isBlank()) return null
            val body = text.split(Regex("\\*+")).joinToString("[a-z]+") { Regex.escape(it) }
            return Regex(body)
        }

        private fun logMiss(
            wanted: ImportTrack,
            queries: List<String>,
            catalog: Collection<Track>,
            wider: Collection<Track>,
        ) {
            fun fmt(t: Track) = "${t.title} | ${t.artist} | ${t.durationMs / 1000}s | ${t.isrc}"
            val core = flat(TrackMatching.cleanTitle(wanted.title))
            fun relevant(t: Track) = TrackMatcher.sharesArtist(wanted.artist, t.artist) || (core.length >= 4 && flat(t.title).contains(core))
            Log.d(
                "GamutImport",
                "MISS ${wanted.title} | ${wanted.artist} | ${wanted.durationMs?.div(1000)}s\n  queries=$queries" +
                    "\n  catalog(${catalog.size})=" + catalog.filter { relevant(it) }.take(8).joinToString { fmt(it) } +
                    "\n  wider(${wider.size})=" + wider.filter { relevant(it) }.take(8).joinToString { fmt(it) },
            )
        }

        private suspend fun lookup(query: String): CatalogResult {
            answers[query]?.let { return CatalogResult.Found(it) }
            val result = catalog.search(query)
            if (result is CatalogResult.Found) answers[query] = result.tracks
            return result
        }

        private class WiderOutcome(
            val match: Track?,
            val complete: Boolean,
            val seen: List<Track>,
        )

        private suspend fun widerSearch(
            query: String,
            target: TrackMatcher.Target,
        ): WiderOutcome {
            var match: Track? = null
            var complete = false
            val seen = ArrayList<Track>()
            withTimeoutOrNull(WIDER_TIMEOUT_MS) {
                search.search(query).collect { result ->
                    seen.addAll(result.tracks)
                    if (match == null) match = pick(result.tracks, target)?.first
                    if (result.isFinal && result.tracks.isNotEmpty()) complete = true
                }
            }
            return WiderOutcome(match, complete, seen)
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
            val title =
                TrackMatching
                    .cleanTitle(wanted.title)
                    .replace("\"", " ")
                    .split(Regex("\\s+"))
                    .filterNot { it.contains('*') }
                    .joinToString(" ")
                    .trim()
            if (title.isBlank()) return emptyList()
            val artist = leadArtist(wanted.artist)
            val scriptVariants = TrackMatcher.queries(target).drop(if (TrackMatcher.primaryArtist(target.artist).isBlank()) 1 else 2)
            return buildList {
                swappedParts(wanted.title)?.let { (outer, inner) -> add("$inner $outer") }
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
            const val WIDER_TIMEOUT_MS = 20_000L
            const val WIDER_ATTEMPTS = 2
            const val SWAPPED_TOLERANCE_SEC = 15
            const val CENSORED_TOLERANCE_SEC = 5
            val SWAPPED = Regex("""([^()\[\]]+?)\s*\(([^()]+)\)""")
            val VERSION_TAG = Regex("""\b(feat|ft|with|remix|live|version|edit|acoustic|instrumental|sped|slowed|demo|mix)\b""", RegexOption.IGNORE_CASE)
            val ARTIST_SPLIT = Regex("""\s*(?:[,;&/]|\s(?:feat\.?|ft\.?|with|x)\s)\s*""", RegexOption.IGNORE_CASE)
        }
    }
