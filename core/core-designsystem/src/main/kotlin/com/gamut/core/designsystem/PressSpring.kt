package com.gamut.core.designsystem

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Stable
internal class PressSpring(
    private val scope: CoroutineScope,
) {
    var depth by mutableFloatStateOf(0f)
        private set

    var touch by mutableStateOf(Offset.Unspecified)
        private set

    private var releaseAt by mutableFloatStateOf(HELD)
    private var speed = 0f
    private var job: Job? = null

    fun down(at: Offset) {
        touch = at
        releaseAt = HELD
        job?.cancel()
        job =
            scope.launch {
                val sink = launch { run(1f, BounceDefaults.PressSpec) }
                snapshotFlow { depth >= releaseAt }.first { it }
                sink.cancel()
                run(0f, BounceDefaults.ReleaseSpec)
            }
    }

    fun up() {
        releaseAt = TAP_DEPTH
    }

    fun cancel() {
        releaseAt = -1f
    }

    private suspend fun run(
        target: Float,
        spec: AnimationSpec<Float>,
    ) {
        animate(depth, target, initialVelocity = speed, animationSpec = spec) { value, velocity ->
            depth = value
            speed = velocity
        }
        depth = target
        speed = 0f
    }

    private companion object {
        const val HELD = Float.MAX_VALUE
        const val TAP_DEPTH = 0.7f
    }
}
