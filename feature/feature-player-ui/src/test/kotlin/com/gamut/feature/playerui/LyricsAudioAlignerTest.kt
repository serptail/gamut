package com.gamut.feature.playerui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LyricsAudioAlignerTest {
    private val durationMs = 10_000L

    private fun envelope(vararg voicedMs: LongRange): FloatArray =
        FloatArray(100) { i ->
            val at = i * 100L
            if (voicedMs.any { at >= it.first && at < it.last }) 1f else 0f
        }

    private fun line(
        timestampMs: Long,
        vararg words: String,
        exact: Boolean = false,
    ) = LyricsLine(
        timestampMs = timestampMs,
        text = words.joinToString(" "),
        endMs = timestampMs + 5_000L,
        words = words.map { LyricsWord(timestampMs, timestampMs + 1, it) },
        exact = exact,
    )

    private fun assertNear(
        expected: Long,
        actual: Long,
    ) = assertTrue("expected ~$expected but was $actual", abs(expected - actual) <= 2)

    @Test
    fun aTooShortEnvelopeLeavesTheLinesAlone() {
        val lines = listOf(line(0, "one", "two", "three"))

        assertTrue(lines === LyricsAudioAligner.refine(lines, FloatArray(31), durationMs))
    }

    @Test
    fun anUnknownDurationLeavesTheLinesAlone() {
        val lines = listOf(line(0, "one", "two", "three"))

        assertTrue(lines === LyricsAudioAligner.refine(lines, envelope(0L..2_000L), 0L))
    }

    @Test
    fun exactTimingsAndSingleWordLinesAreNeverRewritten() {
        val exact = line(0, "one", "two", "three", exact = true)
        val single = line(4_000, "solo")

        val out = LyricsAudioAligner.refine(listOf(exact, single), envelope(0L..2_000L, 3_500L..6_000L), durationMs)

        assertEquals(listOf(exact, single), out)
    }

    @Test
    fun wordsAreSpreadOverTheVoicedPartsAndSkipTheSilence() {
        val lines = listOf(line(0, "one", "two", "three"))

        val words = LyricsAudioAligner.refine(lines, envelope(0L..2_000L, 3_500L..6_000L), durationMs).single().words

        assertNear(0, words[0].startMs)
        assertNear(1_227, words[0].endMs)
        assertNear(1_227, words[1].startMs)
        assertNear(3_954, words[1].endMs)
        assertNear(6_000, words[2].endMs)
        words.forEach { word ->
            assertTrue("no word may start inside the silence", word.startMs <= 2_000 || word.startMs >= 3_500)
            assertTrue("every word has a duration", word.endMs > word.startMs)
        }
        words.zipWithNext().forEach { (a, b) -> assertTrue("words stay in order", b.startMs >= a.startMs && b.startMs >= a.endMs - 1) }
    }

    @Test
    fun theLineEndMovesToTheEndOfTheLastVoicedRun() {
        val lines = listOf(line(0, "one", "two", "three"))

        val out = LyricsAudioAligner.refine(lines, envelope(0L..2_000L, 3_500L..6_000L), durationMs).single()

        assertNear(6_000, out.endMs)
    }

    @Test
    fun aBriefPauseIsBridgedSoTheLineIsLeftAsIs() {
        val lines = listOf(line(0, "one", "two", "three"))

        val out = LyricsAudioAligner.refine(lines, envelope(0L..2_000L, 2_300L..4_000L), durationMs)

        assertEquals(lines, out)
    }

    @Test
    fun aLineIsNeverStretchedPastTheStartOfTheNextLine() {
        val lines = listOf(line(0, "one", "two", "three"), line(4_000, "four", "five"))

        val out = LyricsAudioAligner.refine(lines, envelope(0L..2_000L, 3_500L..6_000L), durationMs)

        assertTrue("first line ends by ${out[0].endMs}", out[0].endMs <= 4_000)
    }
}
