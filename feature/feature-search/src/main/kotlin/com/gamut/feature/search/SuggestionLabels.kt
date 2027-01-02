package com.gamut.feature.search

internal object SuggestionLabels {
    private const val DAY_MS = 86_400_000L
    private const val DOT = " \u00B7 "

    fun of(
        s: Suggestion,
        now: Long,
    ): String =
        when (s) {
            is Suggestion.Artist ->
                join("Artist", if (s.followed) "Following" else s.fans.takeIf { it > 0 }?.let { "${formatCount(it)} fans" })

            is Suggestion.Song -> join(reason(s, now) ?: if (s.isVideo) "Video" else "Song", s.artist)
            is Suggestion.Album -> join("Album", s.artist)
            is Suggestion.Video -> join("Video", s.artist, s.plays)
            is Suggestion.Tag -> s.kind
            is Suggestion.Text -> ""
        }

    private fun reason(
        s: Suggestion.Song,
        now: Long,
    ): String? {
        if (s.favorite) return "In your favorites"
        val played = s.playedAtMs ?: return null
        val days = (now - played) / DAY_MS
        return when {
            days < 1 -> "Played recently"
            days < 7 -> "Played this week"
            days < 31 -> "Played this month"
            else -> "Played before"
        }
    }

    private fun join(vararg parts: String?): String = parts.filter { !it.isNullOrBlank() }.joinToString(DOT)
}
