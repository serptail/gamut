package com.gamut.core.model

data class MotionCover(
    val videoUrl: String,
)

fun interface MotionCoverProvider {
    suspend fun resolve(track: Track): MotionCover?
}
