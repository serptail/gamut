package com.gamut.core.network

import com.gamut.core.common.TextMatch

internal fun albumKey(name: String): String =
    TextMatch
        .norm(name)
        .removeSuffix(" single")
        .removeSuffix(" ep")
        .trim()

internal fun albumNameMatches(
    wanted: String?,
    got: String,
): Boolean {
    val w = albumKey(wanted.orEmpty())
    val g = albumKey(got)
    if (w.length < 2 || g.length < 2) return false
    return w == g || w.startsWith(g) || g.startsWith(w)
}

internal fun isExactAlbumName(
    wanted: String?,
    got: String,
): Boolean = albumKey(wanted.orEmpty()) == albumKey(got)

internal fun artistMatches(
    wantedArtist: String,
    candidateArtist: String,
): Boolean {
    val wanted = TextMatch.primaryArtist(wantedArtist)
    val got = TextMatch.norm(candidateArtist)
    return wanted.isNotBlank() && got.isNotBlank() && (got.contains(wanted) || wanted.contains(got))
}

internal fun artistMatchesAny(
    wantedArtist: String,
    candidates: List<String>,
): Boolean = candidates.any { artistMatches(wantedArtist, it) }

internal fun <T> rankAlbumCandidates(
    wantedAlbum: String?,
    wantedArtist: String,
    candidates: List<T>,
    name: (T) -> String,
    artists: (T) -> List<String>,
    hasVideo: (T) -> Boolean = { false },
): List<T> =
    candidates
        .filter { albumNameMatches(wantedAlbum, name(it)) && artistMatchesAny(wantedArtist, artists(it)) }
        .sortedWith(
            compareBy<T>(
                { !isExactAlbumName(wantedAlbum, name(it)) },
                { !hasVideo(it) },
            ),
        )

private val TITLE_FEATURING =
    Regex("""\s*[(\[]\s*(?:feat|ft|featuring|with)\b[^)\]]*[)\]]""", RegexOption.IGNORE_CASE)

internal fun titleKey(title: String): String = TextMatch.norm(title.replace(TITLE_FEATURING, " "))

private val SEARCH_NOISE =
    Regex(
        """\[[^]]*]|\((?:official|lyrics?|audio|video|visualizer|hd|hq)[^)]*\)|\s+-\s+topic$""",
        RegexOption.IGNORE_CASE,
    )

internal fun cleanSearchTerm(value: String): String =
    value
        .replace(SEARCH_NOISE, " ")
        .replace(Regex("\\s+"), " ")
        .trim()
