package com.gamut.core.designsystem

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

private const val COMMIT_SHARE = 0.34f
private const val LEAVE_SHARE = 0.3f
private const val ARRIVE_SHARE = 0.16f
private const val NEW_TRACK_WAIT_MS = 420L

@Stable
internal class TrackLane(
    private val scope: CoroutineScope,
) {
    private var x by mutableFloatStateOf(0f)
    private var width by mutableFloatStateOf(1f)
    private var pull = 0f
    private var job: Job? = null

    internal var track by mutableStateOf<Any?>(null)
    internal var onNext: () -> Unit = {}
    internal var onPrevious: () -> Unit = {}

    internal fun resize(px: Int) {
        width = px.toFloat().coerceAtLeast(1f)
    }

    internal fun grab() {
        job?.cancel()
        pull = MotionMath.unstretch(x, width)
    }

    internal fun dragBy(delta: Float) {
        pull += delta
        x = MotionMath.stretch(pull, width)
    }

    internal fun release(velocity: Float) {
        val landing = MotionMath.coast(pull, velocity)
        val direction = if (landing < 0f) -1 else 1
        job =
            scope.launch {
                if (abs(landing) < width * COMMIT_SHARE || pull * landing < 0f) {
                    slide(0f, velocity * MotionMath.stretchRate(pull, width), GamutMotion.edge)
                    return@launch
                }
                val leaving = track
                slide(direction * width * LEAVE_SHARE, 0f, GamutMotion.springOf(response = 0.2f, threshold = 1f))
                if (direction < 0) onNext() else onPrevious()
                withTimeoutOrNull(NEW_TRACK_WAIT_MS) { snapshotFlow { track }.first { it != leaving } }
                x = -direction * width * ARRIVE_SHARE
                slide(0f, 0f, GamutMotion.springOf(response = 0.4f, bounce = 0.18f, threshold = 0.5f))
            }
    }

    private suspend fun slide(
        to: Float,
        velocity: Float,
        spec: AnimationSpec<Float>,
    ) {
        animate(x, to, initialVelocity = velocity, animationSpec = spec) { value, _ -> x = value }
        x = to
    }

    internal val offset: Float get() = x

    internal val visibility: Float get() = 1f - (abs(x) / (width * LEAVE_SHARE)).coerceIn(0f, 1f)
}

internal fun Modifier.onLane(
    lane: TrackLane,
    depth: Float,
): Modifier =
    graphicsLayer {
        translationX = lane.offset * depth
        alpha = lane.visibility
    }

@Composable
internal fun rememberTrackLane(
    track: Any?,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
): TrackLane {
    val scope = rememberCoroutineScope()
    val lane = remember(scope) { TrackLane(scope) }
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    lane.onNext = { next() }
    lane.onPrevious = { previous() }
    SideEffect { lane.track = track }
    return lane
}

private enum class Heading { Undecided, Up, Sideways }

@Composable
internal fun Modifier.stripGestures(lane: TrackLane): Modifier {
    val player = LocalPlayerMotion.current
    return this
        .onSizeChanged { lane.resize(it.width) }
        .pointerInput(lane, player) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val tracker = VelocityTracker()
                tracker.addPointerInputChange(down)
                var heading = Heading.Undecided
                var travelled = Offset.Zero
                var finished = false
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            finished = true
                            break
                        }
                        if (heading == Heading.Undecided && change.isConsumed) break
                        val moved = change.positionChange()
                        tracker.addPointerInputChange(change)
                        if (heading == Heading.Undecided) {
                            travelled += moved
                            if (travelled.getDistance() < viewConfiguration.touchSlop) continue
                            heading =
                                when {
                                    abs(travelled.x) >= abs(travelled.y) -> Heading.Sideways
                                    travelled.y < 0f && player != null -> Heading.Up
                                    else -> break
                                }
                            if (heading == Heading.Sideways) lane.grab()
                        }
                        change.consume()
                        if (heading == Heading.Up) player?.dragBy(moved.y) else lane.dragBy(moved.x)
                    }
                } finally {
                    val velocity = if (finished) tracker.calculateVelocity() else null
                    when (heading) {
                        Heading.Up -> player?.release(velocity?.y ?: 0f)
                        Heading.Sideways -> lane.release(velocity?.x ?: 0f)
                        Heading.Undecided -> Unit
                    }
                }
            }
        }
}
