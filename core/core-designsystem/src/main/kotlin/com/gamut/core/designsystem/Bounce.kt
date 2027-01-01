package com.gamut.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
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
        val press = remember { Animatable(0f) }
        LaunchedEffect(interactionSource, enabled) {
            press.snapTo(0f)
            if (!enabled) return@LaunchedEffect
            var pulse: Job? = null
            interactionSource.interactions.collect { event ->
                if (event is PressInteraction.Press) {
                    pulse?.cancel()
                    pulse =
                        launch {
                            press.animateTo(1f, BounceDefaults.PressSpec)
                            press.animateTo(0f, BounceDefaults.ReleaseSpec)
                        }
                }
            }
        }
        pressFeedback { press.value }
    }

fun Modifier.pressFeedback(progress: () -> Float): Modifier =
    graphicsLayer {
        val p = progress().coerceIn(0f, 1f)
        if (p == 0f) return@graphicsLayer
        val w = size.width
        val h = size.height
        val longest = maxOf(w, h)
        val wide = w >= 220.dp.toPx()
        val shrink: Float
        val dim: Float
        when {
            longest <= 72.dp.toPx() -> {
                shrink = 0.08f
                dim = 0.15f
            }
            wide && h < 140.dp.toPx() -> {
                shrink = 0f
                dim = 0.35f
            }
            wide -> {
                shrink = 0.012f
                dim = 0.08f
            }
            else -> {
                shrink = 0.03f
                dim = 0.12f
            }
        }
        scaleX = 1f - shrink * p
        scaleY = scaleX
        alpha = 1f - dim * p
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }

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

fun Modifier.bounceOnTouch(
    scaleDown: Float = BounceDefaults.ScaleDown,
    enabled: Boolean = true,
): Modifier =
    composed {
        val press = remember { Animatable(0f) }
        var taps by remember { mutableIntStateOf(0) }
        LaunchedEffect(taps) {
            if (taps == 0) return@LaunchedEffect
            press.animateTo(1f, BounceDefaults.PressSpec)
            press.animateTo(0f, BounceDefaults.ReleaseSpec)
        }
        this
            .pressFeedback { press.value }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    taps++
                }
            }
    }

@Composable
fun InteractionSource.collectIsPulsedAsState(holdMs: Long = BounceDefaults.PulseMs): State<Boolean> {
    val pulsed = remember { mutableStateOf(false) }
    LaunchedEffect(this) {
        coroutineScope {
            var pulse: Job? = null
            interactions.collect { event ->
                if (event is PressInteraction.Press) {
                    pulse?.cancel()
                    pulse =
                        launch {
                            pulsed.value = true
                            delay(holdMs)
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

    val PressSpec = spring<Float>(dampingRatio = 1f, stiffness = 1800f)
    val ReleaseSpec = spring<Float>(dampingRatio = 1f, stiffness = 500f)

    val ThumbSpec = spring<Float>(dampingRatio = 0.5f, stiffness = 500f)
}
