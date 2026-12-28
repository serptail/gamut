package com.gamut.feature.playerui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationTimingTest {
    private val original = listOf(LyricsWord(1_000, 2_000, "hola"), LyricsWord(3_000, 4_000, "amor"))

    @Test
    fun matchesTheOriginalStartEndAndPause() {
        val words = timeTranslatedWords("dear love", original)

        assertEquals(listOf("dear", "love"), words.map { it.text })
        assertEquals(listOf(1_000L, 3_000L), words.map { it.startMs })
        assertEquals(listOf(2_000L, 4_000L), words.map { it.endMs })
    }

    @Test
    fun keepsPunctuationAndOrder() {
        val text = "\u00bfHello, my love?"
        val words = timeTranslatedWords(text, original)

        assertEquals(listOf("\u00bfHello,", "my", "love?"), words.map { it.text })
        assertEquals(1_000L, words.first().startMs)
        assertEquals(4_000L, words.last().endMs)
        assertTrue(words.zipWithNext().all { (a, b) -> a.endMs <= b.startMs })
    }

    @Test
    fun leavesLineSyncedLyricsWithoutWords() {
        assertTrue(timeTranslatedWords("dear love", emptyList()).isEmpty())
    }
}
