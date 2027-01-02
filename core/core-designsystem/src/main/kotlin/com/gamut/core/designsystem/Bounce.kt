package com.gamut.core.designsystem

import androidx.compose.animation.core.SpringSpec
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun Modifier.bounceOnPress(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
): Modifier =
    composed {
        val scope = rememberCoroutineScope()
        val press = remember(scope) { PressSpring(scope) }
        LaunchedEffect(interactionSource, enabled) {
            press.cancel()
            if (!enabled) return@LaunchedEffect
            interactionSource.interactions.collect { event ->
                when (event) {
                    is PressInteraction.Press -> press.down(event.pressPosition)
                    is PressInteraction.Release -> press.up()
                    is PressInteraction.Cancel -> press.cancel()
                }
            }
        }
        pressFeedback(touch = { press.touch }) { press.depth }
    }

fun Modifier.pressFeedback(
    touch: () -> Offset = { Offset.Unspecified },
    progress: () -> Float,
): Modifier =
    graphicsLayer {
        val p = progress()
        if (p == 0f || size.width <= 0f || size.height <= 0f) return@graphicsLayer
        val longestDp = maxOf(size.width, size.height) / density
        val small = longestDp <= SMALL_DP
        val row = size.width > size.height * ROW_RATIO
        val scale = 1f - MotionMath.pressDrop(longestDp) * p
        scaleX = scale
        scaleY = scale
        val at = touch()
        if (!small && at.isSpecified) {
            val side = (at.x / size.width * 2f - 1f).coerceIn(-1f, 1f)
            if (row) {
                transformOrigin = TransformOrigin(0.5f - side * ROW_GIVE, 0.5f)
            } else {
                rotationY = side * CARD_LEAN * p
                cameraDistance = CAMERA_DISTANCE
            }
        }
        val dim = if (row && !small) ROW_DIM else CONTROL_DIM
        alpha = 1f - dim * p.coerceIn(0f, 1f)
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }

private const val SMALL_DP = 72f
private const val ROW_RATIO = 2.2f
private const val ROW_GIVE = 0.3f
private const val ROW_DIM = 0.24f
private const val CONTROL_DIM = 0.14f
private const val CARD_LEAN = 3.5f
private const val CAMERA_DISTANCE = 14f

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.bounceClickable(
    enabled: Boolean = true,
    role: Role? = null,
    onClickLabel: String? = null,
    scaleDown: Float = BounceDefaults.ScaleDown,
    haptics: Boolean = false,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onDoubleClick: (() -> Unit)? = null,
    focusShape: Shape = RoundedCornerShape(16.dp),
    focusIndicator: Boolean = true,
    onClick: () -> Unit,
): Modifier =
    composed {
        val interaction = remember { MutableInteractionSource() }
        val haptic = LocalHapticFeedback.current
        this
            .bounceOnPress(interaction, enabled)
            .hoverable(interaction, enabled)
            .focusRing(focusShape, visible = focusIndicator)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = role,
                onClickLabel = onClickLabel,
                onLongClickLabel = onLongClickLabel,
                onLongClick =
                    onLongClick?.let { long ->
                        {
                            if (haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            long()
                        }
                    },
                onDoubleClick = onDoubleClick,
                onClick = {
                    if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
    }

fun Modifier.bounceOnTouch(enabled: Boolean = true): Modifier =
    composed {
        val scope = rememberCoroutineScope()
        val press = remember(scope) { PressSpring(scope) }
        this
            .pressFeedback(touch = { press.touch }) { press.depth }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    press.down(down.position)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                    } while (event.changes.any { it.pressed })
                    press.up()
                }
            }
    }

@Composable
fun InteractionSource.collectIsPulsedAsState(holdMs: Long = BounceDefaults.PulseMs): State<Boolean> {
    val pulsed = remember { mutableStateOf(false) }
    LaunchedEffect(this) {
        coroutineScope {
            var release: Job? = null
            var pressedAt = 0L
            interactions.collect { event ->
                when (event) {
                    is PressInteraction.Press -> {
                        release?.cancel()
                        pressedAt = System.nanoTime()
                        pulsed.value = true
                    }

                    is PressInteraction.Release -> {
                        release =
                            launch {
                                delay(holdMs - (System.nanoTime() - pressedAt) / 1_000_000L)
                                pulsed.value = false
                            }
                    }

                    is PressInteraction.Cancel -> {
                        pulsed.value = false
                    }
                }
            }
        }
    }
    return pulsed
}

object BounceDefaults {
    const val ScaleDown = 0.96f

    const val ScaleDownSmall = 0.88f

    const val HoverScale = 1.02f

    const val PulseMs = 110L

    val PressSpec: SpringSpec<Float> = GamutMotion.springOf(response = 0.16f, threshold = 0.001f)
    val ReleaseSpec: SpringSpec<Float> = GamutMotion.springOf(response = 0.34f, bounce = 0.42f, threshold = 0.001f)

    val ThumbSpec: SpringSpec<Float> = GamutMotion.springOf(response = 0.3f, bounce = 0.38f, threshold = 0.001f)
}
