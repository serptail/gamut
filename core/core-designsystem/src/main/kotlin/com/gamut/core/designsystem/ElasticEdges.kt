package com.gamut.core.designsystem

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val MAX_IMPACT_PX_PER_S = 9_000f
private const val MIN_IMPACT_PX_PER_S = 60f

@Stable
private class ElasticEdge(
    private val scope: CoroutineScope,
    private val orientation: Orientation,
    private val start: Boolean,
    private val end: Boolean,
) : NestedScrollConnection {
    var shown by mutableFloatStateOf(0f)
        private set
    var extent = 0f

    private var pull = 0f
    private var homing: Job? = null

    private fun along(offset: Offset) = if (orientation == Orientation.Vertical) offset.y else offset.x

    private fun along(velocity: Velocity) = if (orientation == Orientation.Vertical) velocity.y else velocity.x

    private fun offset(amount: Float) = if (orientation == Orientation.Vertical) Offset(0f, amount) else Offset(amount, 0f)

    private fun velocity(amount: Float) = if (orientation == Orientation.Vertical) Velocity(0f, amount) else Velocity(amount, 0f)

    private fun opens(amount: Float) = if (amount > 0f) start else end

    private fun moveTo(next: Float) {
        pull = next
        shown = MotionMath.stretch(next, extent)
    }

    fun hold() {
        homing?.cancel()
        homing = null
    }

    fun letGo() {
        if (pull != 0f && homing?.isActive != true) goHome(0f)
    }

    private fun goHome(velocityPx: Float) {
        hold()
        val speed = velocityPx.coerceIn(-MAX_IMPACT_PX_PER_S, MAX_IMPACT_PX_PER_S) * MotionMath.stretchRate(pull, extent)
        homing =
            scope.launch {
                animate(
                    initialValue = shown,
                    targetValue = 0f,
                    initialVelocity = speed,
                    animationSpec = GamutMotion.edge,
                ) { value, _ ->
                    shown = value
                    pull = MotionMath.unstretch(value, extent)
                }
                shown = 0f
                pull = 0f
            }
    }

    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        val delta = along(available)
        if (source != NestedScrollSource.UserInput || delta == 0f || pull == 0f) return Offset.Zero
        hold()
        if (pull * delta > 0f) return Offset.Zero
        val used = if (abs(delta) >= abs(pull)) -pull else delta
        moveTo(pull + used)
        return offset(used)
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        val delta = along(available)
        if (source != NestedScrollSource.UserInput || delta == 0f || !opens(delta)) return Offset.Zero
        hold()
        moveTo(pull + delta)
        return offset(delta)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (pull == 0f) return Velocity.Zero
        val speed = along(available)
        if (speed * pull < 0f) {
            goHome(0f)
            return Velocity.Zero
        }
        goHome(speed)
        return velocity(speed)
    }

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity {
        val speed = along(available)
        if (abs(speed) < MIN_IMPACT_PX_PER_S || !opens(speed) || pull != 0f) return Velocity.Zero
        goHome(speed)
        return velocity(speed)
    }
}

fun Modifier.elasticColumn(
    top: Boolean = true,
    bottom: Boolean = true,
): Modifier = elasticEdges(Orientation.Vertical, top, bottom)

fun Modifier.elasticRow(): Modifier = elasticEdges(Orientation.Horizontal, start = true, end = true)

private fun Modifier.elasticEdges(
    orientation: Orientation,
    start: Boolean,
    end: Boolean,
): Modifier =
    composed {
        val scope = rememberCoroutineScope()
        val edge = remember(scope, orientation, start, end) { ElasticEdge(scope, orientation, start, end) }
        val vertical = orientation == Orientation.Vertical
        Modifier
            .onSizeChanged { edge.extent = (if (vertical) it.height else it.width).toFloat() }
            .nestedScroll(edge)
            .pointerInput(edge) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    edge.hold()
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                    edge.letGo()
                }
            }.drawWithContent {
                if (edge.shown == 0f) {
                    drawContent()
                } else {
                    clipRect(
                        left = if (vertical) -size.width else 0f,
                        top = if (vertical) 0f else -size.height,
                        right = if (vertical) size.width * 2f else size.width,
                        bottom = if (vertical) size.height else size.height * 2f,
                    ) { this@drawWithContent.drawContent() }
                }
            }.graphicsLayer { if (vertical) translationY = edge.shown else translationX = edge.shown }
    }
