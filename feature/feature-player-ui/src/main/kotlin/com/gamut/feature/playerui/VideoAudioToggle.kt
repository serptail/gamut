package com.gamut.feature.playerui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.bold.MusicNotes
import com.adamglin.phosphoricons.bold.VideoCamera
import com.adamglin.phosphoricons.fill.MusicNotes
import com.adamglin.phosphoricons.fill.VideoCamera
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.MotionMath
import com.gamut.feature.playerui.components.DepthIcon
import com.gamut.feature.playerui.components.bounceTap
import kotlinx.coroutines.launch

private val SegmentWidth = 37.dp
private val ThumbHeight = 26.dp
private val TrackInset = 3.dp
private val GlyphSize = 16.dp
private const val THUMB_ELASTICITY = 0.6f
private const val TRACK_ALPHA = 0.16f
private const val THUMB_ALPHA = 0.28f
private const val BREATH = 0.22f
private const val RESTING = 0.62f

internal val LocalVideoLoading = compositionLocalOf { false }

@Composable
internal fun VideoAudioToggle(
    videoOn: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val ink = playerInk()
    val loading = LocalVideoLoading.current && videoOn
    val place = remember { Animatable(if (videoOn) 1f else 0f) }
    LaunchedEffect(videoOn) { place.animateTo(if (videoOn) 1f else 0f, GamutMotion.snap) }
    val breath by rememberBreath(loading)
    val on by rememberUpdatedState(videoOn)
    val toggle by rememberUpdatedState(onToggle)
    val step = with(LocalDensity.current) { SegmentWidth.toPx() }
    val drag = rememberDraggableState { delta -> scope.launch { place.snapTo((place.value + delta / step).coerceIn(0f, 1f)) } }

    Box(
        modifier
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                contentDescription =
                    when {
                        loading -> "Music video loading. Switch to audio only"
                        videoOn -> "Music video on. Switch to audio only"
                        else -> "Audio only. Switch to music video"
                    }
            }.draggable(
                state = drag,
                orientation = Orientation.Horizontal,
                onDragStopped = { velocity ->
                    val video = MotionMath.coast(place.value, velocity / step) > 0.5f
                    if (video != on) toggle()
                    place.animateTo(if (video) 1f else 0f, GamutMotion.snap)
                    place.animateTo(if (on) 1f else 0f, GamutMotion.snap)
                },
            ).bounceTap(onClick = onToggle, scaleDown = 0.94f)
            .padding(horizontal = 6.dp, vertical = 5.dp),
    ) {
        Box(
            Modifier
                .clip(CircleShape)
                .background(ink.copy(alpha = TRACK_ALPHA))
                .padding(TrackInset)
                .size(width = SegmentWidth * 2, height = ThumbHeight)
                .drawBehind {
                    val p = place.value.coerceIn(0f, 1f)
                    val left = MotionMath.spanStart(p, THUMB_ELASTICITY) * step
                    val right = MotionMath.spanEnd(p, THUMB_ELASTICITY) * step
                    drawRoundRect(
                        color = ink.copy(alpha = THUMB_ALPHA + BREATH * breath),
                        topLeft = Offset(left, 0f),
                        size = Size(right - left, size.height),
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                },
        ) {
            Segment(Alignment.CenterStart, PhosphorIcons.Bold.MusicNotes, PhosphorIcons.Fill.MusicNotes) { 1f - place.value }
            Segment(Alignment.CenterEnd, PhosphorIcons.Bold.VideoCamera, PhosphorIcons.Fill.VideoCamera) { place.value }
        }
    }
}

@Composable
private fun BoxScope.Segment(
    side: Alignment,
    outline: ImageVector,
    filled: ImageVector,
    chosen: () -> Float,
) {
    Box(Modifier.align(side).size(SegmentWidth, ThumbHeight), contentAlignment = Alignment.Center) {
        DepthIcon(
            outline,
            null,
            Modifier.graphicsLayer {
                val p = chosen().coerceIn(0f, 1f)
                alpha = RESTING * (1f - p)
                scaleX = 0.92f + 0.08f * p
                scaleY = scaleX
            },
            tint = playerInk(),
            size = GlyphSize,
        )
        DepthIcon(
            filled,
            null,
            Modifier.graphicsLayer {
                val p = chosen().coerceIn(0f, 1f)
                alpha = p
                scaleX = 0.92f + 0.08f * p
                scaleY = scaleX
            },
            tint = playerInk(),
            size = GlyphSize,
        )
    }
}

@Composable
private fun rememberBreath(active: Boolean): State<Float> =
    if (active) {
        rememberInfiniteTransition(label = "avBreath").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(700, easing = GamutMotion.Standard), RepeatMode.Reverse),
            label = "avBreathValue",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
