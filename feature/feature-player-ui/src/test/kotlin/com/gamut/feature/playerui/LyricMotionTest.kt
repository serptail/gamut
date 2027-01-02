package com.gamut.feature.playerui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LyricMotionTest {
    private fun line(
        start: Long,
        vararg words: Pair<String, LongRange>,
    ) = FlowLine(start, words.joinToString(" ") { it.first }, words.map { FlowWord(it.second.first, it.second.last, it.first) })

    private val song =
        listOf(
            line(1_000, "one" to 1_000L..1_300L, "two" to 1_300L..2_000L),
            line(2_000, "right" to 2_000L..2_400L, "after" to 2_400L..3_000L),
            line(3_500, "early" to 3_300L..3_900L, "word" to 3_900L..6_000L),
            line(5_000, "over" to 5_000L..5_500L, "top" to 5_500L..6_500L),
            line(14_000, "late" to 14_000L..15_000L),
        ).withInstrumentalBreaks()
    private val timeline = LyricTimeline(song)

    @Test
    fun aLineIsFullyPresentWhenItsFirstWordStarts() {
        song.forEachIndexed { i, line ->
            if (!line.isGap) assertEquals(1f, timeline.cues[i].presence(line.words.first().startMs), 0.0001f)
        }
    }

    @Test
    fun colourStartsOnTheWordEvenAheadOfTheLinesOwnTime() {
        val early = song.first { it.text == "early word" }
        assertEquals(3_300L, early.firstSoundMs)
        song.flatMap { it.words }.forEach { word ->
            assertEquals(0f, word.lettersAt(word.startMs), 0f)
            assertTrue(word.lettersAt(word.startMs + 16) > 0f)
        }
    }

    @Test
    fun travelAlwaysStartsBeforeTheFirstWord() {
        timeline.cues.forEachIndexed { i, cue -> if (!song[i].isGap) assertTrue(cue.focusMs <= cue.soundMs - 190) }
        assertTrue(timeline.cues.zipWithNext().all { (a, b) -> a.focusMs <= b.focusMs })
    }

    @Test
    fun aLineStaysLitUntilItHasBeenSung() {
        song.forEachIndexed { i, line -> line.lastSoundMs?.let { assertEquals(1f, timeline.cues[i].warmth(it), 0f) } }
    }

    @Test
    fun overlappingLineWaitsForTheOneBeingSung() {
        val held = song.indexOfFirst { it.text == "early word" }
        assertEquals(held, timeline.focusAt(5_200))
        assertEquals(held + 1, timeline.focusAt(5_800))
    }

    @Test
    fun breaksAreAddedOnlyForLongSilences() {
        assertEquals(1, song.count { it.isGap })
        assertEquals(6_500L, song.first { it.isGap }.timeMs)
    }

    @Test
    fun syllablesAreLitOnTheirOwnTime() {
        val word = FlowWord(0, 1_000, "hello", listOf(LyricsSyllable(0, 200, 0, 2), LyricsSyllable(600, 1_000, 2, 5)))
        assertEquals(1f, word.lettersAt(100), 0.01f)
        assertEquals(2f, word.lettersAt(400), 0.01f)
        assertEquals(3.5f, word.lettersAt(800), 0.01f)
    }

    @Test
    fun everyLetterBelongsToAWord() {
        val line = FlowLine(0, "(Oh, don't) go", listOf(FlowWord(0, 1, "Oh,"), FlowWord(1, 2, "don't"), FlowWord(2, 3, "go")))
        val covered = line.spans.flatten().toSet()
        line.text.forEachIndexed { i, c -> if (!c.isWhitespace()) assertTrue(i in covered) }
    }

    @Test
    fun untimedLinesAreWashedInWithinHalfASecond() {
        val line = FlowLine(1_000, "a line with no word times at all in it").lit()
        assertEquals(1_000L, line.words.first().startMs)
        assertTrue(line.words.last().endMs <= 1_620L)
    }

    @Test
    fun everyWordEndsLitAndOnlyEverGetsBrighter() {
        fun lightAt(
            front: InkFront,
            x: Float,
        ) = when (front) {
            InkFront.Waiting -> 0f
            InkFront.Lit -> 1f
            is InkFront.Passing -> 1f - ((x - front.litTo) / (front.waitingFrom - front.litTo)).coerceIn(0f, 1f)
        }
        for (width in 5..900 step 7) {
            val word = FlowWord(1_000, 1_000L + width * 2, "x".repeat(1 + width / 20))
            val wide = width * 1.013f
            for (share in listOf(0f, 0.5f, 1f)) {
                var last = 0f
                for (t in 950L..word.endMs + 50 step 8) {
                    val sung = word.lettersAt(t) / word.text.length * wide
                    val light = lightAt(frontAt(sung, wide, 88.7f, t >= word.endMs), wide * share)
                    assertTrue(light >= last - 0.0001f)
                    last = light
                }
                assertEquals(1f, last, 0f)
            }
            assertEquals(InkFront.Lit, frontAt(0f, wide, 88.7f, finished = true))
        }
    }

    @Test
    fun wordsNeverJump() {
        val word = FlowWord(1_000, 2_200, "hold")
        var last = word.swell(0)
        for (t in 0L..6_000L step 8) {
            val now = word.swell(t)
            assertTrue(abs(now - last) < 0.09f)
            last = now
        }
        assertEquals(0f, last, 0.001f)
    }

    private fun play(
        ticker: LyricTicker,
        speed: Double,
        seconds: Int,
        noise: (Int) -> Long = { 0L },
        told: Double = speed,
        check: (real: Double, shown: Long) -> Unit,
    ) {
        var report = 0L
        var at = 0.0
        for (frame in 0..seconds * 60) {
            val now = frame * 1000.0 / 60
            if (frame % 15 == 0) {
                at = now
                report = (now * speed).toLong() + noise(frame / 15)
            }
            check(now * speed, ticker.frame(now, report, at, 0, told))
        }
    }

    @Test
    fun clockStaysCloseAndNeverRunsBackwards() {
        for (speed in listOf(0.75, 1.0, 1.5)) {
            var last = 0L
            play(LyricTicker(0), speed, 20, { if (it % 2 == 0) 12L else -12L }) { real, shown ->
                assertTrue(shown >= last)
                last = shown
                if (real > 3_000) assertTrue("off by ${shown - real}", abs(shown - real) < 25)
            }
        }
    }

    @Test
    fun clockFindsTheSpeedWhenItWasToldWrong() {
        var last = 0L
        play(LyricTicker(0), 1.0, 30, told = 1.25) { real, shown ->
            assertTrue(shown >= last)
            last = shown
            if (real > 9_000) assertTrue("off by ${shown - real}", abs(shown - real) < 25)
        }
    }

    @Test
    fun clockIgnoresOneBadReportAndFollowsASeek() {
        val ticker = LyricTicker(0)
        play(ticker, 1.0, 10, { if (it == 20) 2_000L else 0L }) { real, shown -> if (real > 500) assertTrue(abs(shown - real) < 25) }
        assertEquals(60_000.0, ticker.frame(10_016.0, 60_000, 10_016.0, 1).toDouble(), 1.0)
    }

    @Test
    fun clockBelievesALastingChange() {
        val ticker = LyricTicker(0)
        play(ticker, 1.0, 10, { if (it >= 16) 900L else 0L }) { real, shown ->
            if (real > 4_600) assertTrue(abs(shown - real - 900) < 25)
        }
    }

    @Test
    fun clockNeverStepsBackOrLurchesWhileTheSongPlays() {
        val troubles =
            mapOf<String, (Int) -> Long>(
                "jitter" to { i -> ((i * 37) % 121) - 60L },
                "slow start" to { i -> if (i < 4) -(i * 130L) else -60L },
                "falls back for good" to { i -> if (i >= 20) -320L else 0L },
                "falls back and returns" to { i -> if (i in 20..23) -300L else 0L },
                "leaps ahead for good" to { i -> if (i >= 20) 280L else 0L },
                "one bad report" to { i -> if (i == 20) -900L else 0L },
                "stalls" to { i -> -((i - 20).coerceIn(0, 3) * 250L) },
                "drifts" to { i -> -(i * 5L) },
            )
        val frame = 1000.0 / 60
        for ((name, noise) in troubles) {
            var last = -1L
            play(LyricTicker(0), 1.0, 20, noise) { real, shown ->
                if (last >= 0) {
                    val step = shown - last
                    assertTrue("$name: stepped back $step at $real", step >= 0)
                    assertTrue("$name: lurched $step at $real", step <= frame * 2)
                }
                last = shown
            }
        }
    }

    @Test
    fun aFalseStopDoesNotReplayTheWord() {
        val ticker = LyricTicker(0)
        var shown = 0L
        play(ticker, 1.0, 5) { _, now -> shown = now }
        assertEquals(shown, ticker.park(shown - 180, 0))
        ticker.unpin()
        assertTrue(ticker.frame(5_050.0, shown - 180, 5_040.0, 0) >= shown)
        assertEquals(shown - 180, ticker.park(shown - 180, 1))
    }

    @Test
    fun aWordNeverUnsingsItself() {
        val beats = listOf(LyricsSyllable(1_000, 1_500, 0, 4), LyricsSyllable(1_300, 1_800, 2, 6), LyricsSyllable(1_250, 1_400, 1, 3))
        val word = FlowWord(1_000, 1_800, "abcdef", beats)
        var last = 0f
        for (t in 900L..1_900L) {
            val now = word.lettersAt(t)
            assertTrue(now >= last)
            last = now
        }
        assertEquals(6f, last, 0f)
    }
}
