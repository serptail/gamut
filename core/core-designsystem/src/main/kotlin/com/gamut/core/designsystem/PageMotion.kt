package com.gamut.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable

private const val MAX_THROW = 8f

@Stable
class PageMotion(
    initial: Float = 0f,
) {
    private val place = Animatable(initial, GamutMotion.PAGE_PRECISION)
    private var thrown = 0f

    val value: Float get() = place.value

    suspend fun stop() = place.stop()

    suspend fun snapTo(target: Float) {
        thrown = 0f
        place.snapTo(target)
    }

    suspend fun dragBy(delta: Float) = place.snapTo(MotionMath.dragPage(place.value, delta))

    fun throwAt(velocity: Float) {
        thrown = velocity.coerceIn(-MAX_THROW, MAX_THROW)
    }

    suspend fun glideTo(target: Float) {
        val velocity = if (thrown != 0f) thrown else place.velocity
        thrown = 0f
        place.animateTo(target, GamutMotion.page, initialVelocity = velocity)
    }
}
