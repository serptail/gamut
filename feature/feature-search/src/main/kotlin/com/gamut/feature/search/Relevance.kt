package com.gamut.feature.search

import com.gamut.core.common.TextMatch
import com.gamut.core.common.TrackIdentity
import kotlin.math.min

internal class SearchKey(
    val raw: String,
) {
    val folded: String = TrackIdentity.fold(raw)
    val words: List<String> = FuzzyScore.words(folded)
    val joined: String = folded.replace(" ", "")

    val roman: String? by lazy(LazyThreadSafetyMode.NONE) {
        if (TextMatch.isLatinText(raw)) null else TextMatch.romanize(raw).takeIf { it.isNotBlank() && it != folded }
    }
}

internal object Relevance {
    const val EXACT = 100
    private const val PREFIX = 90
    private const val JOINED_PREFIX = 84
    private const val WORD_PREFIX = 70
    private const val EVERY_WORD = 65
    private const val TYPO_BEST = 62
    private const val TYPO_WORST = 51
    private const val INSIDE = 50

    private const val TYPO_MIN_CHARS = 4
    private const val TYPO_MIN_SCORE = 0.60

    fun of(
        typed: SearchKey,
        name: SearchKey,
    ): Int {
        val direct = plain(typed, name)
        if (direct >= WORD_PREFIX) return direct
        val roman = name.roman ?: return direct
        if (!TextMatch.isLatinText(typed.raw)) return direct
        return maxOf(direct, plain(typed, SearchKey(roman)) - 4)
    }

    fun of(
        typed: String,
        name: String,
    ): Int = of(SearchKey(typed), SearchKey(name))

    private fun plain(
        typed: SearchKey,
        name: SearchKey,
    ): Int {
        val q = typed.folded
        val c = name.folded
        if (q.isEmpty() || c.isEmpty()) return 0
        if (q == c) return EXACT
        if (c.startsWith(q)) return PREFIX - min(10, (c.length - q.length) / 3)
        if (typed.joined.length >= 3 && name.joined.startsWith(typed.joined)) {
            return if (typed.joined == name.joined) EXACT - 2 else JOINED_PREFIX - min(8, (name.joined.length - typed.joined.length) / 3)
        }
        if (name.words.any { it.startsWith(q) }) return WORD_PREFIX
        if (c.contains(" $q")) return WORD_PREFIX
        if (typed.words.size > 1 && typed.words.all { t -> name.words.any { it.startsWith(t) } }) return EVERY_WORD
        if (q.length >= TYPO_MIN_CHARS) {
            val fuzzy = FuzzyScore.score(q, c)
            if (fuzzy >= TYPO_MIN_SCORE) {
                return (TYPO_WORST + (fuzzy - TYPO_MIN_SCORE) / (1.0 - TYPO_MIN_SCORE) * (TYPO_BEST - TYPO_WORST)).toInt()
            }
        }
        if (q.length >= 3 && c.contains(q)) return INSIDE
        return 0
    }
}

internal object SpellCheck {
    private const val MIN_CHARS = 4

    fun correction(
        typed: String,
        offered: List<String>,
    ): String? {
        val q = TrackIdentity.fold(typed)
        if (q.length < MIN_CHARS) return null
        val joined = q.replace(" ", "")
        val options = offered.map { it to TrackIdentity.fold(it) }
        if (options.any { (_, o) -> o.startsWith(q) || o.replace(" ", "").startsWith(joined) }) return null
        val limit = if (q.length >= 8) 2 else 1
        return options.firstOrNull { (_, o) -> o.isNotEmpty() && FuzzyScore.editDistance(q, o, limit) in 1..limit }?.first
    }
}
