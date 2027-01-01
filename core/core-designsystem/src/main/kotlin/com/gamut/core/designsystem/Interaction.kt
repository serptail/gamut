package com.gamut.core.designsystem

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.statusBarsPadding

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pressScale(
    onClick: () -> Unit,
    scaleDown: Float = 0.94f,
    hoverScale: Float = 1.02f,
    focusScale: Float = AutoFocusScale,
    enabled: Boolean = true,
    haptics: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    focusCorner: Dp = 16.dp,
    focusIndicator: Boolean = true,
): Modifier =
    composed {
        val scope = rememberCoroutineScope()
        val interaction = remember { PressVisuals(scope) }
        val ringColor = ink(0.9f)
        val fillColor = ink(0.10f)
        val haptic = LocalHapticFeedback.current
        val live = LocalFocusLive.current
        val tv = LocalFormFactor.current == FormFactor.Tv
        val focusScaleResolved = if (focusScale == AutoFocusScale) (if (tv) TvFocusScale else 1f) else focusScale
        val ringWidth = if (tv) TvFocusRingWidth else FocusRingWidth
        interaction.hoverScale = hoverScale
        interaction.focusScale = focusScaleResolved
        this
            .graphicsLayer {
                val s = interaction.scale
                if (s > 1f && size.width > 0f && size.height > 0f) {
                    val grow = FocusMaxGrow.toPx()
                    scaleX = 1f + minOf(s - 1f, grow / size.width)
                    scaleY = 1f + minOf(s - 1f, grow / size.height)
                } else {
                    scaleX = s
                    scaleY = s
                }
            }.pressFeedback { interaction.press }
            .drawWithContent {
                val a = if (focusIndicator) interaction.ring else 0f
                val corner = minOf(focusCorner.toPx(), size.minDimension / 2f)
                if (a > 0.01f) {
                    drawRoundRect(
                        color = fillColor.copy(alpha = fillColor.alpha * a),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                }
                drawContent()
                if (a > 0.01f) {
                    val stroke = ringWidth.toPx()
                    val half = stroke / 2f
                    drawRoundRect(
                        color = ringColor.copy(alpha = ringColor.alpha * a),
                        topLeft = Offset(half, half),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius((corner - half).coerceAtLeast(0f), (corner - half).coerceAtLeast(0f)),
                        style = Stroke(width = stroke),
                    )
                }
            }.focusProperties { if (!live) canFocus = false }
            .hoverable(interaction, enabled)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onLongClick =
                    onLongClick?.let { long ->
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            long()
                        }
                    },
                onClick = {
                    if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
    }

@Stable
private class PressVisuals(
    private val scope: CoroutineScope,
) : MutableInteractionSource {
    var scale by mutableFloatStateOf(1f)
        private set
    var press by mutableFloatStateOf(0f)
        private set
    var ring by mutableFloatStateOf(0f)
        private set

    var hoverScale = 1.02f
    var focusScale = 1f

    private var hovered = false
    private var focused = false
    private var pulse: Job? = null
    private var settle: Job? = null
    private var ringJob: Job? = null

    override val interactions: Flow<Interaction> = emptyFlow()

    override suspend fun emit(interaction: Interaction) = handle(interaction)

    override fun tryEmit(interaction: Interaction): Boolean {
        handle(interaction)
        return true
    }

    private fun rest() =
        when {
            focused -> focusScale
            hovered -> hoverScale
            else -> 1f
        }

    private fun handle(event: Interaction) {
        when (event) {
            is PressInteraction.Press -> {
                settle?.cancel()
                pulse?.cancel()
                pulse =
                    scope.launch {
                        animate(press, 1f, animationSpec = BounceDefaults.PressSpec) { v, _ -> press = v }
                        animate(press, 0f, animationSpec = BounceDefaults.ReleaseSpec) { v, _ -> press = v }
                    }
                return
            }

            is HoverInteraction.Enter -> hovered = true

            is HoverInteraction.Exit -> hovered = false

            is FocusInteraction.Focus -> focused = true

            is FocusInteraction.Unfocus -> focused = false

            else -> Unit
        }
        val ringTarget = if (focused) 1f else 0f
        if (ring != ringTarget) {
            ringJob?.cancel()
            ringJob = scope.launch { animate(ring, ringTarget, animationSpec = tween(120)) { v, _ -> ring = v } }
        }
        if (scale != rest()) {
            settle?.cancel()
            settle = scope.launch { animateScale(rest(), BounceDefaults.ReleaseSpec) }
        }
    }

    private suspend fun animateScale(
        to: Float,
        spec: AnimationSpec<Float>,
    ) {
        animate(scale, to, animationSpec = spec) { v, _ -> scale = v }
    }
}

@Stable
class PressPulseSource(
    private val scope: CoroutineScope,
    private val pressedScale: Float,
    private val holdMs: Long = BounceDefaults.PulseMs,
    private val spec: AnimationSpec<Float> = tween(PulseTweenMs),
) : MutableInteractionSource {
    var scale by mutableFloatStateOf(1f)
        private set

    private var pulse: Job? = null
    private val forward = lazy(LazyThreadSafetyMode.NONE) { MutableInteractionSource() }

    override val interactions: Flow<Interaction> get() = forward.value.interactions

    override suspend fun emit(interaction: Interaction) {
        handle(interaction)
        if (forward.isInitialized()) forward.value.emit(interaction)
    }

    override fun tryEmit(interaction: Interaction): Boolean {
        handle(interaction)
        return if (forward.isInitialized()) forward.value.tryEmit(interaction) else true
    }

    private fun handle(event: Interaction) {
        if (event !is PressInteraction.Press) return
        pulse?.cancel()
        pulse =
            scope.launch {
                val down = launch { animate(scale, pressedScale, animationSpec = spec) { v, _ -> scale = v } }
                delay(holdMs)
                down.cancel()
                animate(scale, 1f, animationSpec = spec) { v, _ -> scale = v }
            }
    }
}

private const val PulseTweenMs = 90

fun Modifier.focusRing(
    shape: Shape = RoundedCornerShape(14.dp),
    visible: Boolean = true,
): Modifier =
    composed {
        var focused by remember { mutableStateOf(false) }
        val color = ink(0.9f)
        val fill = ink(0.10f)
        val live = LocalFocusLive.current
        val width = if (LocalFormFactor.current == FormFactor.Tv) TvFocusRingWidth else FocusRingWidth
        this
            .focusProperties { if (!live) canFocus = false }
            .onFocusChanged { focused = it.isFocused }
            .then(if (focused && visible) Modifier.background(fill, shape).border(width, color, shape) else Modifier)
    }

const val AutoFocusScale: Float = -1f

const val TvFocusScale: Float = 1f

private val FocusMaxGrow = 14.dp

private val FocusRingWidth = 2.dp

val TvFocusRingWidth = 3.dp

fun Modifier.shimmer(): Modifier =
    composed {
        val t = rememberInfiniteTransition(label = "shimmer")
        val x by t.animateFloat(
            initialValue = -0.5f,
            targetValue = 1.5f,
            animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
            label = "shimmer-x",
        )
        val base = ink(0.07f)
        val high = ink(0.15f)
        drawBehind {
            drawRect(
                Brush.horizontalGradient(
                    listOf(base, high, base),
                    startX = size.width * (x - 0.4f),
                    endX = size.width * (x + 0.4f),
                ),
            )
        }
    }

@Composable
fun SkeletonBar(
    width: Dp,
    height: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .shimmer(),
    )
}

@Composable
fun TrackRowSkeleton(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).shimmer())
        Column(Modifier.padding(horizontal = 16.dp)) {
            SkeletonBar(150.dp, 14.dp)
            Spacer(Modifier.height(8.dp))
            SkeletonBar(96.dp, 11.dp)
        }
    }
}

@Composable
fun HeroListSkeleton(
    modifier: Modifier = Modifier,
    rows: Int = 6,
) {
    if (LocalConfiguration.current.screenWidthDp >= 720) {
        val edge = wideEdgeMargin()
        Column(modifier.fillMaxSize().statusBarsPadding().padding(horizontal = edge)) {
            Row(Modifier.padding(top = 64.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Box(Modifier.size(wideHeroArtSize()).clip(RoundedCornerShape(14.dp)).shimmer())
                Column(Modifier.weight(1f).align(Alignment.CenterVertically), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.fillMaxWidth(0.5f).height(34.dp).clip(RoundedCornerShape(10.dp)).shimmer())
                    Box(Modifier.fillMaxWidth(0.3f).height(18.dp).clip(RoundedCornerShape(8.dp)).shimmer())
                    Box(Modifier.width(220.dp).height(48.dp).clip(RoundedCornerShape(50)).shimmer())
                }
            }
            repeat(rows) { TrackRowSkeleton() }
        }
    } else {
        Column(modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).shimmer())
            Spacer(Modifier.height(16.dp))
            repeat(rows) { TrackRowSkeleton(Modifier.padding(horizontal = 24.dp)) }
        }
    }
}
