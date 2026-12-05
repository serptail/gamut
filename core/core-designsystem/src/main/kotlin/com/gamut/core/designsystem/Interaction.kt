package com.gamut.core.designsystem

import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.coroutineScope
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
        val interaction = remember { MutableInteractionSource() }
        val scale = remember { Animatable(1f) }
        val ring = remember { Animatable(0f) }
        val ringColor = ink(0.9f)
        val fillColor = ink(0.10f)
        val haptic = LocalHapticFeedback.current
        val live = LocalFocusLive.current
        val tv = LocalFormFactor.current == FormFactor.Tv
        val focusScaleResolved = if (focusScale == AutoFocusScale) (if (tv) TvFocusScale else 1f) else focusScale
        val ringWidth = if (tv) TvFocusRingWidth else FocusRingWidth
        LaunchedEffect(interaction, scaleDown, hoverScale, focusScaleResolved) {
            val pressSpec = spring<Float>(dampingRatio = 1f, stiffness = 900f)
            val releaseSpec = spring<Float>(dampingRatio = 0.42f, stiffness = 420f)
            var hovered = false
            var focused = false
            var pulse: Job? = null

            fun rest() =
                when {
                    focused -> focusScaleResolved
                    hovered -> hoverScale
                    else -> 1f
                }
            coroutineScope {
                interaction.interactions.collect { event ->
                    when (event) {
                        is PressInteraction.Press -> {
                            pulse?.cancel()
                            pulse =
                                launch {
                                    scale.animateTo(scaleDown, pressSpec)
                                    scale.animateTo(rest(), releaseSpec)
                                }
                        }

                        is HoverInteraction.Enter -> hovered = true

                        is HoverInteraction.Exit -> hovered = false

                        is FocusInteraction.Focus -> focused = true

                        is FocusInteraction.Unfocus -> focused = false
                    }
                    if (event !is PressInteraction.Press) {
                        launch { ring.animateTo(if (focused) 1f else 0f, tween(120)) }
                        if (pulse?.isActive != true) launch { scale.animateTo(rest(), releaseSpec) }
                    }
                }
            }
        }
        this
            .graphicsLayer {
                val s = scale.value
                if (s > 1f && size.width > 0f && size.height > 0f) {
                    val grow = FocusMaxGrow.toPx()
                    scaleX = 1f + minOf(s - 1f, grow / size.width)
                    scaleY = 1f + minOf(s - 1f, grow / size.height)
                } else {
                    scaleX = s
                    scaleY = s
                }
            }.drawWithContent {
                val a = if (focusIndicator) ring.value else 0f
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
