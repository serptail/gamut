package com.gamut.core.network

private val YoutubeVideoId = Regex("^[A-Za-z0-9_-]{11}$")

data class YoutubeCandidate(
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelIsTopicChannel: Boolean,
    val durationMs: Long,
    val viewCount: Long,
    val category: String,
    val isMusicCatalog: Boolean = false,
    val thumbnailUrl: String? = null,
)

data class YoutubeArtistHit(
    val name: String,
    val thumbnailUrl: String?,
    val subscribers: Long = 0,
)

/** An album from the YouTube Music "Albums" search. [playlistUrl] is the playlist that holds its tracks, in album order. */
data class YoutubeAlbumHit(
    val name: String,
    val artist: String,
    val playlistUrl: String,
    val thumbnailUrl: String?,
)

data class YoutubeVideoPage(
    val items: List<YoutubeCandidate>,
    val next: Any? = null,
)

fun isValidYoutubeVideoId(value: String): Boolean = YoutubeVideoId.matches(value)

interface YoutubeMusicSearchSource {
    suspend fun searchSongs(query: String): List<YoutubeCandidate>

    suspend fun searchBroad(query: String): List<YoutubeCandidate>

    /** Ordinary YouTube uploads (official videos, lyric videos, fan uploads) that the Songs category does not list. */
    suspend fun searchVideoUploads(query: String): List<YoutubeCandidate> = emptyList()

    suspend fun musicVideos(
        query: String,
        page: Any? = null,
    ): YoutubeVideoPage? = YoutubeVideoPage(emptyList())

    suspend fun suggestions(query: String): List<String> = emptyList()

    suspend fun searchArtists(query: String): List<YoutubeArtistHit> = emptyList()

    /** YouTube Music albums matching [query], the way the app's own Albums filter lists them. */
    suspend fun searchAlbums(query: String): List<YoutubeAlbumHit> = emptyList()

    /**
     * The albums on [artistName]'s own YouTube Music channel (its Releases tab), which is a real discography listing
     * rather than a search. Empty when the channel is not found by exact name or cannot be read.
     */
    suspend fun artistAlbums(artistName: String): List<YoutubeAlbumHit> = emptyList()

    /** The tracks of a YouTube Music album (or any playlist) in order. Empty when it cannot be read. */
    suspend fun albumTracks(playlistUrl: String): List<YoutubeCandidate> = emptyList()
}
