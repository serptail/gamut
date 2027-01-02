package com.gamut.feature.search

import com.gamut.core.common.TrackIdentity
import com.gamut.core.model.Track
import com.gamut.core.model.VideoStill

internal object SuggestionKeys {
    fun text(value: String) = "q:" + TrackIdentity.fold(value)

    fun artist(name: String) = "artist:" + TrackIdentity.fold(name)

    fun song(
        title: String,
        artist: String,
    ) = "song:" + TrackIdentity.key(title, artist)

    fun album(
        title: String,
        artist: String,
    ) = "album:" + TrackIdentity.fold("$title $artist")

    fun video(id: String) = "video:$id"
}

sealed interface Suggestion {
    val key: String

    enum class Origin { RECENT, COMPLETION }

    data class Text(
        val text: String,
        val origin: Origin,
    ) : Suggestion {
        override val key: String get() = SuggestionKeys.text(text)
    }

    data class Artist(
        val name: String,
        val imageUrl: String?,
        val artistId: Long,
        val fans: Long,
        val followed: Boolean,
        val fromYoutube: Boolean = false,
        val affinity: Double = 0.0,
    ) : Suggestion {
        override val key: String get() = SuggestionKeys.artist(name)
    }

    data class Song(
        val title: String,
        val artist: String,
        val imageUrl: String?,
        val rank: Long,
        val explicit: Boolean,
        val fromYoutube: Boolean = false,
        val track: Track? = null,
        val videoId: String? = null,
        val favorite: Boolean = false,
        val playedAtMs: Long? = null,
    ) : Suggestion {
        override val key: String get() = if (isVideo) "song-" + SuggestionKeys.video(videoId.orEmpty()) else SuggestionKeys.song(title, artist)

        val searchText: String get() = "$title $artist"

        val isVideo: Boolean get() = videoId != null && VideoStill.matches(imageUrl)
    }

    data class Album(
        val title: String,
        val artist: String,
        val imageUrl: String?,
        val albumId: Long,
        val fromYoutube: Boolean = false,
    ) : Suggestion {
        override val key: String get() = SuggestionKeys.album(title, artist)

        val searchText: String get() = "$title $artist"
    }

    data class Video(
        val videoId: String,
        val title: String,
        val artist: String,
        val plays: String?,
    ) : Suggestion {
        override val key: String get() = SuggestionKeys.video(videoId)
    }

    data class Tag(
        val label: String,
        val query: String,
        val kind: String,
    ) : Suggestion {
        override val key: String get() = "tag:$query"
    }
}

internal fun Track.toSuggestion() =
    Suggestion.Song(title, artist, albumArtUrl, rank = 0L, explicit = isExplicit == true, videoId = youtubeVideoId)

data class RemoteSuggestions(
    val completions: List<String> = emptyList(),
    val entities: List<Suggestion> = emptyList(),
    val settled: Boolean = true,
)
