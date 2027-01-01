package com.gamut

import android.content.Intent
import com.gamut.core.model.Track
import com.gamut.core.model.TrackSource
import java.security.MessageDigest

private val VideoId = Regex("[A-Za-z0-9_-]{11}")
private val CoverHosts = listOf("mzstatic.com", "googleusercontent.com", "ytimg.com", "ggpht.com", "dzcdn.net", "scdn.co")

internal fun sharedSongFrom(intent: Intent?): Track? {
    if (intent?.action != Intent.ACTION_VIEW) return null
    val uri = intent.data ?: return null
    val ours =
        (uri.scheme == "gamut" && uri.host == "song") ||
            (uri.scheme == "https" && uri.host == "serptail.github.io" && uri.path.orEmpty().startsWith("/gamut/song"))
    if (!ours) return null
    val title = uri.getQueryParameter("t")?.trim()?.take(200).orEmpty()
    val artist = uri.getQueryParameter("a")?.trim()?.take(200).orEmpty()
    if (title.isEmpty()) return null
    val videoId = uri.getQueryParameter("v")?.takeIf(VideoId::matches)
    val cover =
        uri.getQueryParameter("c")?.takeIf { url ->
            val parsed = android.net.Uri.parse(url)
            val host = parsed.host.orEmpty()
            parsed.scheme == "https" && CoverHosts.any { host == it || host.endsWith(".$it") }
        }
    return Track(
        isrc = videoId?.let { "youtube:$it" } ?: "link:" + sha1("$artist|$title".lowercase()).take(16),
        title = title,
        artist = artist,
        durationMs = 0L,
        albumArtUrl = cover,
        source = if (videoId != null) TrackSource.YOUTUBE else TrackSource.ITUNES,
        youtubeVideoId = videoId,
    )
}

private fun sha1(text: String): String =
    MessageDigest
        .getInstance("SHA-1")
        .digest(text.toByteArray())
        .joinToString("") { "%02x".format(it) }
