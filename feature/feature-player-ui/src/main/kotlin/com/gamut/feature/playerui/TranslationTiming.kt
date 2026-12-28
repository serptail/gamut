package com.gamut.feature.playerui

import java.text.BreakIterator

internal fun timeTranslatedWords(
    translated: String,
    original: List<LyricsWord>,
): List<LyricsWord> {
    val total = original.sumOf { it.text.length }
    if (total == 0) return emptyList()
    val spans = wordRanges(translated)
    val letters = spans.sumOf { it.last - it.first + 1 }
    var done = 0
    return spans.map { span ->
        val length = span.last - span.first + 1
        val start = timeAt(original, total, done.toFloat() / letters, isStart = true)
        done += length
        val end = timeAt(original, total, done.toFloat() / letters, isStart = false)
        LyricsWord(start, end.coerceAtLeast(start), translated.substring(span.first, span.last + 1))
    }
}

private fun timeAt(
    words: List<LyricsWord>,
    totalChars: Int,
    fraction: Float,
    isStart: Boolean,
): Long {
    val target = fraction * totalChars
    var before = 0
    for (word in words) {
        val after = before + word.text.length
        val inside = if (isStart) target < after - EDGE else target <= after + EDGE
        if (inside) {
            val through = ((target - before) / word.text.length.coerceAtLeast(1)).coerceIn(0f, 1f)
            return word.startMs + (through * (word.endMs - word.startMs)).toLong()
        }
        before = after
    }
    return words.last().endMs
}

private const val EDGE = 0.001f

private fun wordRanges(text: String): List<IntRange> {
    val breaks = BreakIterator.getWordInstance()
    breaks.setText(text)
    val ranges = mutableListOf<IntRange>()
    var pendingStart = -1
    var from = breaks.first()
    var to = breaks.next()
    while (to != BreakIterator.DONE) {
        val piece = text.substring(from, to)
        when {
            piece.isBlank() -> Unit

            piece.any { it.isLetterOrDigit() } -> {
                ranges += (if (pendingStart >= 0) pendingStart else from) until to
                pendingStart = -1
            }

            ranges.isNotEmpty() && ranges.last().last + 1 == from -> {
                ranges[ranges.lastIndex] = ranges.last().first until to
            }

            pendingStart < 0 -> pendingStart = from
        }
        from = to
        to = breaks.next()
    }
    if (pendingStart >= 0) ranges += pendingStart until text.trimEnd().length
    return ranges
}
