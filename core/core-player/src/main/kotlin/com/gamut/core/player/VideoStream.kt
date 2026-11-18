package com.gamut.core.player

import com.gamut.core.model.Track

data class VideoStream(
    val videoId: String,
    val url: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val codec: String?,
    val expiresAtMs: Long,
    val headers: Map<String, String> = emptyMap(),
    val profileId: String? = null,
)

fun interface VideoStreamProvider {
    suspend fun resolve(
        track: Track,
        forceRefresh: Boolean,
    ): VideoStream?
}
