package com.gamut.core.model

data class MotionCover(
    val videoUrl: String,
    val tallUrl: String? = null,
) {
    fun urlFor(preferTall: Boolean): String = if (preferTall) tallUrl ?: videoUrl else videoUrl
}

fun interface MotionCoverProvider {
    suspend fun resolve(track: Track): MotionCover?
}
