package com.gamut.feature.resolver

import com.gamut.core.common.TextMatch
import com.gamut.core.model.ResolutionMethod
import com.gamut.core.model.ResolvedSource
import com.gamut.core.model.Track
import com.gamut.core.model.TrackSource
import com.gamut.core.network.YoutubeCandidate
import com.gamut.core.network.YoutubeMusicSearchSource
import com.gamut.core.player.PlaybackSettings
import com.gamut.core.player.StreamQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

sealed class ResolveFailure(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    class NoCandidates(
        val query: String,
    ) : ResolveFailure("No candidates for $query")

    class LowScore(
        val best: Double,
        val bestTitle: String,
    ) : ResolveFailure("Best candidate score: $best")

    class Timeout(
        val stage: String,
    ) : ResolveFailure("Timed out at $stage")
}

interface YoutubeCandidateRepository {
    suspend fun songs(track: Track): List<YoutubeCandidate>

    suspend fun broad(track: Track): List<YoutubeCandidate>

    /** Ordinary YouTube uploads, for songs that are not in the Songs category. */
    suspend fun videos(track: Track): List<YoutubeCandidate> = emptyList()
}

/**
 * The searches to run for a track, best guess first: the catalog's own spelling, the same without release decorations
 * ("(feat. X)", "- Remastered 2011"), and the same in Latin letters for songs written in another script, because the
 * upload is often named in Latin letters even when the catalog is not.
 */
internal fun searchQueries(track: Track): List<String> {
    val raw = "${track.artist} ${track.title}".trim()
    val core = TextMatch.coreTitle(track.title)
    val cleaned = "${track.artist} $core".trim()
    val roman = if (TextMatch.isLatinText(raw)) "" else TextMatch.romanize("${track.artist} $core")
    return listOf(raw, cleaned, roman).filter { it.isNotBlank() }.distinctBy { TextMatch.fold(it) }
}

class YoutubeCandidateRepositoryImpl
    @Inject
    constructor(
        private val source: YoutubeMusicSearchSource,
    ) : YoutubeCandidateRepository {
        override suspend fun songs(track: Track) = merged(track, MAX_SONG_QUERIES) { source.searchSongs(it) }

        // yt-dlp is slow to start, so the broad search runs once, with the catalog's own spelling.
        override suspend fun broad(track: Track) = source.searchBroad(searchQueries(track).first())

        override suspend fun videos(track: Track) = merged(track, MAX_VIDEO_QUERIES) { source.searchVideoUploads(it) }

        private suspend fun merged(
            track: Track,
            maxQueries: Int,
            search: suspend (String) -> List<YoutubeCandidate>,
        ): List<YoutubeCandidate> =
            coroutineScope {
                searchQueries(track)
                    .take(maxQueries)
                    .map { query -> async { search(query) } }
                    .awaitAll()
                    .flatten()
                    .distinctBy { it.videoId }
            }

        private companion object {
            const val MAX_SONG_QUERIES = 3
            const val MAX_VIDEO_QUERIES = 2
        }
    }

interface AudioSourceRepository {
    suspend fun audioUrl(
        videoId: String,
        forceRefresh: Boolean = false,
        quality: StreamQuality? = null,
    ): Result<String>

    fun clearCache() {}
}

@Singleton
class AudioSourceRepositoryImpl
    @Inject
    constructor(
        private val engine: AndroidYtDlpEngine,
        private val newPipe: NewPipeYoutubeSource,
        private val settings: PlaybackSettings,
        @ApplicationScope private val appScope: CoroutineScope,
    ) : AudioSourceRepository {
        private val cache = java.util.concurrent.ConcurrentHashMap<String, CachedAudio>()
        private val inFlight = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.Deferred<Result<String>>>()

        override fun clearCache() {
            cache.clear()
            engine.forgetAll()
        }

        override suspend fun audioUrl(
            videoId: String,
            forceRefresh: Boolean,
            quality: StreamQuality?,
        ): Result<String> {
            val q = quality ?: settings.effectiveQuality()
            val key = "$videoId|${q.name}"
            if (forceRefresh) {
                cache.keys.removeIf { it.startsWith("$videoId|") }
                inFlight.keys.removeIf { it.startsWith("$videoId|") }
                engine.forget(videoId)
            }
            cache[key]?.takeIf { it.expiresAtMs > System.currentTimeMillis() }?.let {
                return Result.success(it.url)
            }
            val job =
                inFlight.computeIfAbsent(key) {
                    appScope.async {
                        try {
                            val result =
                                kotlinx.coroutines
                                    .withTimeoutOrNull(AUDIO_PRIMARY_TIMEOUT_MS) { newPipe.audioUrl(videoId, q) }
                                    ?.fold(
                                        onSuccess = { Result.success(it) },
                                        onFailure = { engine.audioUrl(videoId, q) },
                                    )
                                    ?: engine.audioUrl(videoId, q)
                            result.onSuccess { url -> cache[key] = CachedAudio(url, expiryOf(url)) }
                            result
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure<String>(e)
                        }
                    }
                }
            job.invokeOnCompletion { inFlight.remove(key, job) }
            return job.await()
        }

        private fun expiryOf(url: String): Long =
            Regex("[?&]expire=(\\d+)")
                .find(url)
                ?.groupValues
                ?.get(1)
                ?.toLongOrNull()
                ?.times(1_000L)
                ?.minus(120_000L)
                ?: System.currentTimeMillis() + 20 * 60_000L

        private data class CachedAudio(
            val url: String,
            val expiresAtMs: Long,
        )

        private companion object {
            const val AUDIO_PRIMARY_TIMEOUT_MS = 8_000L
        }
    }

class ResolveTrackSourceUseCase
    @Inject
    constructor(
        private val sources: ResolvedSourceRepository,
        private val candidates: YoutubeCandidateRepository,
        private val scorer: CandidateScorer,
        @ApplicationScope private val appScope: CoroutineScope,
    ) {
        suspend operator fun invoke(track: Track): Result<ResolvedSource> =
            try {
                Result.success(resolveOrThrow(track))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }

        private suspend fun resolveOrThrow(track: Track): ResolvedSource {
            val resolutionKey = track.resolutionKey()
            sources.getLocal(resolutionKey)?.let { return it }
            val remote =
                try {
                    withTimeoutOrNull(REMOTE_LOOKUP_TIMEOUT_MS) { sources.getRemote(resolutionKey) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            remote?.let {
                sources.saveLocal(it)
                return it
            }

            val youtubeVideoId = track.youtubeVideoId
            if (track.source == TrackSource.YOUTUBE && !youtubeVideoId.isNullOrBlank()) {
                val direct = ResolvedSource(resolutionKey, youtubeVideoId, ResolutionMethod.DIRECT, 1.0f, 0)
                sources.saveLocal(direct)
                appScope.launch { sources.submitRemote(direct) }
                return direct
            }

            val found = gather(track)
            val result =
                found.selected?.copy(isrc = resolutionKey)
                    ?: when {
                        // A search that ran out of time means we never saw everything, so say that instead of "no match".
                        found.timedOut -> throw ResolveFailure.Timeout("search")
                        found.pool.isEmpty() -> throw ResolveFailure.NoCandidates(track.title)
                        else -> throw ResolveFailure.LowScore(scorer.rank(found.pool, track).first().score, found.pool.first().title)
                    }
            if (result.confidenceScore >= CandidateScorer.ACCEPT) {
                sources.saveLocal(result)
                appScope.launch { sources.submitRemote(result) }
            }
            return result
        }

        private class Gathered(
            val pool: List<YoutubeCandidate>,
            val selected: ResolvedSource?,
            val timedOut: Boolean,
        )

        /**
         * Looks for the song on YouTube, quickest source first, and stops as soon as something is a confident match.
         *
         * The Songs search starts immediately. If it has not produced a confident match within [HEDGE_MS] (or it finished
         * with a weak one), the video-upload search and the slow yt-dlp search start too and run alongside it, instead of
         * waiting for each one to fail first. The extra searches run in the app scope, because the yt-dlp call blocks and
         * cannot be interrupted: waiting for it to wind down would hold the result back even after a match was found.
         */
        private suspend fun gather(track: Track): Gathered {
            val songsJob = appScope.async { fetch(SEARCH_TIMEOUT_MS) { candidates.songs(track) } }
            var broadJob: Deferred<List<YoutubeCandidate>?>? = null
            var videosJob: Deferred<List<YoutubeCandidate>?>? = null
            try {
                var pool = emptyList<YoutubeCandidate>()
                var selected: ResolvedSource? = null
                var timedOut = false

                fun take(
                    found: List<YoutubeCandidate>?,
                    strict: Boolean,
                ) {
                    if (found == null) {
                        timedOut = true
                        return
                    }
                    val usable = if (strict) found.filter { strictBroadOk(it, track) } else found
                    pool = (pool + usable).distinctBy { it.videoId }
                    selected = scorer.selectBest(pool, track)
                }

                fun confident() = selected?.let { it.confidenceScore >= CandidateScorer.ACCEPT } == true

                val pending = LinkedHashMap<Deferred<List<YoutubeCandidate>?>, Boolean>()
                withTimeoutOrNull(HEDGE_MS) { songsJob.join() }
                if (songsJob.isCompleted) {
                    take(songsJob.await(), strict = false)
                    if (confident()) return Gathered(pool, selected, timedOut)
                } else {
                    pending[songsJob] = false
                }

                val broad = appScope.async { fetch(BROAD_TIMEOUT_MS) { candidates.broad(track) } }
                val videos = appScope.async { fetch(VIDEO_TIMEOUT_MS) { candidates.videos(track) } }
                broadJob = broad
                videosJob = videos
                pending[videos] = true
                pending[broad] = true

                // Take whichever search answers first, so a slow one never holds back a result that is already in.
                while (pending.isNotEmpty()) {
                    val finished =
                        select<Deferred<List<YoutubeCandidate>?>> {
                            for (job in pending.keys) job.onAwait { job }
                        }
                    take(finished.await(), strict = pending.remove(finished) == true)
                    if (confident()) break
                }
                return Gathered(pool, selected, timedOut)
            } finally {
                songsJob.cancel()
                broadJob?.cancel()
                videosJob?.cancel()
            }
        }

        // null means the search ran out of time; a search that fails counts as finding nothing.
        private suspend fun fetch(
            timeoutMs: Long,
            block: suspend () -> List<YoutubeCandidate>,
        ): List<YoutubeCandidate>? =
            try {
                withTimeoutOrNull(timeoutMs) { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }

        // Results from the broad searches are noisy, so they must at least name the artist and be about the right length.
        private fun strictBroadOk(
            candidate: YoutubeCandidate,
            track: Track,
        ): Boolean {
            val candidateText = candidate.title + " " + candidate.channelName
            val artistHit =
                TextMatch.toks(track.artist).any { it in TextMatch.toks(candidateText) } ||
                    TextMatch.romanToks(track.artist).any { TextMatch.looseContains(TextMatch.romanToks(candidateText), it) }
            val durationOk =
                candidate.durationMs <= 0L || track.durationMs <= 0L ||
                    kotlin.math.abs(candidate.durationMs - track.durationMs) <= BROAD_DURATION_SLACK_MS
            return artistHit && durationOk
        }

        private companion object {
            const val SEARCH_TIMEOUT_MS = 8_000L
            const val BROAD_TIMEOUT_MS = 6_000L
            const val VIDEO_TIMEOUT_MS = 5_000L
            const val HEDGE_MS = 1_500L
            const val BROAD_DURATION_SLACK_MS = 25_000L
            const val REMOTE_LOOKUP_TIMEOUT_MS = 1_500L
        }
    }

private fun Track.resolutionKey(): String =
    isrc.takeIf { it.isNotBlank() }
        ?: "fallback:${listOf(
            artist,
            title,
            durationMs.toString(),
        ).joinToString("|") { value -> TextMatch.fold(value) }}"
