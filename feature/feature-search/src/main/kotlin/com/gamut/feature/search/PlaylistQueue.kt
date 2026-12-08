package com.gamut.feature.search

import com.gamut.core.model.Track

internal const val PLAYLIST_PAGE = 100

internal const val PLAYLIST_MAX_TRACKS = 2_000

internal object PlaylistQueue {
    fun limitFor(
        index: Int,
        maxTracks: Int = PLAYLIST_MAX_TRACKS,
    ): Int = (maxTracks - index).coerceIn(0, PLAYLIST_PAGE)

    fun nextIndex(
        index: Int,
        rawCount: Int,
        knownTotal: Int,
        maxTracks: Int = PLAYLIST_MAX_TRACKS,
    ): Int? {
        if (rawCount <= 0) return null
        val next = index + rawCount
        if (knownTotal > 0 && next >= knownTotal) return null
        if (next >= maxTracks) return null
        return next
    }

    fun fresh(
        page: List<Track>,
        queuedIsrcs: Set<String>,
    ): List<Track> {
        val seen = HashSet<String>()
        return page.filter { it.isrc !in queuedIsrcs && seen.add(it.isrc) }
    }

    fun holds(
        queueIsrcs: Collection<String>,
        anchor: Set<String>,
    ): Boolean = anchor.isNotEmpty() && queueIsrcs.toHashSet().containsAll(anchor)
}
