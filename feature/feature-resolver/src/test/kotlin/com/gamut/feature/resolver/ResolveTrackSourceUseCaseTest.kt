package com.gamut.feature.resolver

import com.gamut.core.model.ResolvedSource
import com.gamut.core.model.Track
import com.gamut.core.network.YoutubeCandidate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class ResolveTrackSourceUseCaseTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @After
    fun tearDown() {
        scope.cancel()
    }

    private class FakeSources : ResolvedSourceRepository {
        val saved = mutableListOf<ResolvedSource>()

        override suspend fun getLocal(isrc: String): ResolvedSource? = null

        override suspend fun getRemote(isrc: String): ResolvedSource? = null

        override suspend fun saveLocal(source: ResolvedSource) {
            saved += source
        }

        override suspend fun submitRemote(source: ResolvedSource) = Unit
    }

    private class FakeCandidates(
        private val songs: suspend () -> List<YoutubeCandidate> = { emptyList() },
        private val broad: suspend () -> List<YoutubeCandidate> = { emptyList() },
        private val videos: suspend () -> List<YoutubeCandidate> = { emptyList() },
    ) : YoutubeCandidateRepository {
        val songCalls = AtomicInteger()
        val broadCalls = AtomicInteger()
        val videoCalls = AtomicInteger()

        override suspend fun songs(track: Track): List<YoutubeCandidate> {
            songCalls.incrementAndGet()
            return songs()
        }

        override suspend fun broad(track: Track): List<YoutubeCandidate> {
            broadCalls.incrementAndGet()
            return broad()
        }

        override suspend fun videos(track: Track): List<YoutubeCandidate> {
            videoCalls.incrementAndGet()
            return videos()
        }
    }

    private fun candidate(
        id: String,
        title: String,
        channel: String,
        topic: Boolean = false,
        durationMs: Long = 200_000L,
    ) = YoutubeCandidate(
        videoId = id,
        title = title,
        channelName = channel,
        channelIsTopicChannel = topic,
        durationMs = durationMs,
        viewCount = 1_000L,
        category = "songs",
    )

    private fun useCase(
        sources: FakeSources,
        candidates: FakeCandidates,
    ) = ResolveTrackSourceUseCase(sources, candidates, CandidateScorer(), scope)

    private val blinding = Track(isrc = "USUG11904206", title = "Blinding Lights", artist = "The Weeknd", durationMs = 200_000L)
    private val russian = Track(isrc = "RUA012300001", title = "Каждый раз", artist = "Монеточка", durationMs = 200_000L)

    @Test
    fun aConfidentSongsResultIsUsedWithoutStartingTheOtherSearches() =
        runBlocking {
            val sources = FakeSources()
            val candidates = FakeCandidates(songs = { listOf(candidate("hit", "Blinding Lights", "The Weeknd - Topic", topic = true)) })

            val result = useCase(sources, candidates)(blinding)

            assertEquals("hit", result.getOrThrow().youtubeVideoId)
            assertEquals(0, candidates.broadCalls.get())
            assertEquals(0, candidates.videoCalls.get())
            assertEquals(1, sources.saved.size)
        }

    @Test
    fun aSongOutsideTheSongsCategoryIsFoundAmongOrdinaryUploads() =
        runBlocking {
            val sources = FakeSources()
            val candidates =
                FakeCandidates(
                    videos = { listOf(candidate("upload", "The Weeknd - Blinding Lights (Official Video)", "TheWeekndVEVO")) },
                )

            val result = useCase(sources, candidates)(blinding)

            assertEquals("upload", result.getOrThrow().youtubeVideoId)
            assertEquals(1, candidates.videoCalls.get())
        }

    @Test
    fun aSlowSongsSearchDoesNotHoldBackAResultThatIsAlreadyIn() =
        runBlocking {
            val candidates =
                FakeCandidates(
                    songs = {
                        delay(60_000)
                        emptyList()
                    },
                    videos = { listOf(candidate("upload", "The Weeknd - Blinding Lights (Official Video)", "TheWeekndVEVO")) },
                )
            val started = System.nanoTime()

            val result = useCase(FakeSources(), candidates)(blinding)

            val elapsedMs = (System.nanoTime() - started) / 1_000_000
            assertEquals("upload", result.getOrThrow().youtubeVideoId)
            assertTrue("took ${elapsedMs}ms; the Songs search alone is allowed 8000ms", elapsedMs < 5_000)
        }

    @Test
    fun aCyrillicSongIsFoundOnAChannelNamedInLatinLetters() =
        runBlocking {
            val upload = candidate("monet", "MONETOCHKA - Каждый раз (official video)", "MONETOCHKA")
            val candidates = FakeCandidates(songs = { listOf(upload) })

            val result = useCase(FakeSources(), candidates)(russian)

            assertEquals("monet", result.getOrThrow().youtubeVideoId)
        }

    @Test
    fun aWeakMatchIsPlayedButNotRememberedAsAGoodOne() =
        runBlocking {
            val sources = FakeSources()
            val title = "Everything Is Not What It Seems"
            val obscure = Track(isrc = "GBA012300003", title = title, artist = "Obscure Band", durationMs = 200_000L)
            val candidates = FakeCandidates(songs = { listOf(candidate("label", title, "Some Label Records")) })

            val result = useCase(sources, candidates)(obscure)

            assertEquals("label", result.getOrThrow().youtubeVideoId)
            assertTrue(sources.saved.isEmpty())
        }

    @Test
    fun nothingAnywhereIsReportedAsNoCandidatesNotATimeout() =
        runBlocking {
            val result = useCase(FakeSources(), FakeCandidates())(blinding)

            assertTrue(result.exceptionOrNull() is ResolveFailure.NoCandidates)
        }

    @Test
    fun onlyUnrelatedResultsAreReportedAsNoReliableMatch() =
        runBlocking {
            val candidates =
                FakeCandidates(
                    songs = { listOf(candidate("other", "Completely Different Song", "Other Channel")) },
                    videos = { listOf(candidate("other2", "Another Unrelated Video", "Other Channel")) },
                )

            val result = useCase(FakeSources(), candidates)(blinding)

            assertTrue(result.exceptionOrNull() is ResolveFailure.LowScore)
        }

    @Test
    fun searchQueriesCoverTheCatalogSpellingTheCleanedTitleAndTheRomanizedForm() {
        val decorated = Track(isrc = "x", title = "Blinding Lights - Remastered 2011", artist = "The Weeknd", durationMs = 1L)

        assertEquals(
            listOf("The Weeknd Blinding Lights - Remastered 2011", "The Weeknd Blinding Lights"),
            searchQueries(decorated),
        )
        assertEquals(listOf("The Weeknd Blinding Lights"), searchQueries(blinding))
        assertEquals(
            listOf("Монеточка Каждый раз", "monetochka kazhdyi raz"),
            searchQueries(russian),
        )
    }
}
