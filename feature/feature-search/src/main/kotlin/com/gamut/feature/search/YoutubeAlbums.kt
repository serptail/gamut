package com.gamut.feature.search

import com.gamut.core.network.YoutubeAlbumHit

/** Albums that exist only on YouTube Music use ids of this form; the rest of the id is the playlist id. */
internal const val YOUTUBE_ALBUM_PREFIX = "yt-album:"

internal object YoutubeAlbums {
    fun idOf(playlistUrl: String): String? =
        playlistUrl
            .substringAfter("list=", "")
            .substringBefore('&')
            .takeIf { it.length >= 10 }
            ?.let { YOUTUBE_ALBUM_PREFIX + it }

    fun playlistUrl(id: String): String = "https://www.youtube.com/playlist?list=" + id.removePrefix(YOUTUBE_ALBUM_PREFIX)

    /**
     * The albums in [hits] that [known] (the catalog's list) does not already have, as album cards. Matching ignores
     * edition decorations, so "Album (Deluxe Edition)" on YouTube does not show up next to "Album" from the catalog.
     * The subtitle carries the artist, as it does for the charts, because the album screen reads the artist from it.
     */
    fun missing(
        artist: String,
        known: List<DiscoverItem>,
        hits: List<YoutubeAlbumHit>,
    ): List<DiscoverItem> {
        val have = known.map { AlbumMatch.key(it.title) }.toSet()
        return hits
            .filter { AlbumMatch.key(it.name).let { key -> key.isNotBlank() && key !in have } }
            .distinctBy { AlbumMatch.key(it.name) }
            .mapNotNull { hit ->
                YoutubeAlbums.idOf(hit.playlistUrl)?.let { id ->
                    DiscoverItem(id = id, title = hit.name, subtitle = artist, imageUrl = hit.thumbnailUrl.orEmpty())
                }
            }
    }
}
