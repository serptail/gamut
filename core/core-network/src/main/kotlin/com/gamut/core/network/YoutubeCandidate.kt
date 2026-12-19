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

fun isValidYoutubeVideoId(value: String): Boolean = YoutubeVideoId.matches(value)

interface YoutubeMusicSearchSource {
    suspend fun searchSongs(query: String): List<YoutubeCandidate>

    suspend fun searchBroad(query: String): List<YoutubeCandidate>

    /** Ordinary YouTube uploads (official videos, lyric videos, fan uploads) that the Songs category does not list. */
    suspend fun searchVideoUploads(query: String): List<YoutubeCandidate> = emptyList()

    suspend fun suggestions(query: String): List<String> = emptyList()

    suspend fun searchArtists(query: String): List<YoutubeArtistHit> = emptyList()
}
