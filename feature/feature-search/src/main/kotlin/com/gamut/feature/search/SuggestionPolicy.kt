package com.gamut.feature.search

import com.gamut.core.common.TrackIdentity

internal data class SuggestionBudget(
    val maxRows: Int,
    val maxArtists: Int,
    val maxSongs: Int,
    val maxAlbums: Int,
    val maxRecents: Int,
) {
    val hidden: Boolean get() = maxRows <= 0

    companion object {
        val HIDDEN = SuggestionBudget(0, 0, 0, 0, 0)
    }
}

internal object SuggestionPolicy {
    const val HIDE_AFTER_CHARS = 28
    const val HIDE_AFTER_WORDS = 6
    const val DECISIVE_MARGIN = 25.0
    private const val DECISIVE_ROWS = 3

    fun budget(
        typed: String,
        submitted: Boolean,
    ): SuggestionBudget {
        if (submitted) return SuggestionBudget.HIDDEN
        val folded = TrackIdentity.fold(typed)
        if (folded.length < 2) return SuggestionBudget.HIDDEN
        val words = folded.split(' ').count { it.isNotEmpty() }
        if (typed.trim().length > HIDE_AFTER_CHARS || words >= HIDE_AFTER_WORDS) return SuggestionBudget.HIDDEN

        val rows =
            when {
                folded.length <= 3 -> 6
                folded.length <= 6 -> 5
                folded.length <= 12 -> 4
                else -> 3
            }
        return SuggestionBudget(
            maxRows = rows,
            maxArtists = 2,
            maxSongs = if (rows >= 5) 3 else 2,
            maxAlbums = if (rows >= 5) 2 else 1,
            maxRecents = if (folded.length <= 3) 2 else 1,
        )
    }

    fun isDecisive(
        typedLength: Int,
        scoresDescending: List<Double>,
    ): Boolean {
        if (typedLength < 4 || scoresDescending.isEmpty()) return false
        val first = scoresDescending[0]
        val second = scoresDescending.getOrNull(1) ?: return true
        return first - second >= DECISIVE_MARGIN
    }

    fun rowsToShow(
        budget: SuggestionBudget,
        typedLength: Int,
        scoresDescending: List<Double>,
    ): Int {
        val cap = if (isDecisive(typedLength, scoresDescending)) minOf(budget.maxRows, DECISIVE_ROWS) else budget.maxRows
        return minOf(cap, scoresDescending.size)
    }
}
