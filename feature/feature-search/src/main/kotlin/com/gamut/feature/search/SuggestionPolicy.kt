package com.gamut.feature.search

import com.gamut.core.common.TrackIdentity

internal data class SuggestionBudget(
    val maxRows: Int,
    val maxArtists: Int,
    val maxSongs: Int,
    val maxAlbums: Int,
    val maxCompletions: Int,
    val maxRecents: Int,
) {
    val hidden: Boolean get() = maxRows <= 0

    companion object {
        val HIDDEN = SuggestionBudget(0, 0, 0, 0, 0, 0)
    }
}

internal object SuggestionPolicy {
    const val HIDE_AFTER_CHARS = 40
    const val HIDE_AFTER_WORDS = 8
    const val MAX_VIDEOS = 8

    fun budget(
        typed: String,
        submitted: Boolean,
    ): SuggestionBudget {
        if (submitted) return SuggestionBudget.HIDDEN
        val folded = TrackIdentity.fold(typed)
        if (folded.isEmpty()) return SuggestionBudget.HIDDEN
        val words = folded.split(' ').count { it.isNotEmpty() }
        if (typed.trim().length > HIDE_AFTER_CHARS || words >= HIDE_AFTER_WORDS) return SuggestionBudget.HIDDEN
        return when {
            folded.length <= 3 -> SuggestionBudget(12, maxArtists = 5, maxSongs = 4, maxAlbums = 1, maxCompletions = 4, maxRecents = 3)
            folded.length <= 6 -> SuggestionBudget(11, maxArtists = 3, maxSongs = 4, maxAlbums = 2, maxCompletions = 4, maxRecents = 2)
            folded.length <= 12 -> SuggestionBudget(10, maxArtists = 2, maxSongs = 4, maxAlbums = 2, maxCompletions = 4, maxRecents = 2)
            else -> SuggestionBudget(8, maxArtists = 1, maxSongs = 4, maxAlbums = 2, maxCompletions = 3, maxRecents = 1)
        }
    }
}
