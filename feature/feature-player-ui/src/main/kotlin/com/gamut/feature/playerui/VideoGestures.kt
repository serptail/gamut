package com.gamut.feature.playerui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.gamut.feature.playerui.components.ChainWindowMs
import com.gamut.feature.playerui.components.DoubleTapSeek
import com.gamut.feature.playerui.components.SeekIndicator
import com.gamut.feature.playerui.components.VolumeHud
import com.gamut.feature.playerui.components.VolumePill
import kotlinx.coroutines.delay

internal fun Modifier.videoVolumeDrag(hud: VolumeHud): Modifier =
    pointerInput(hud) {
        val edge = 24.dp.toPx()
        var active = false
        var start = 0f
        var travelled = 0f
        detectVerticalDragGestures(
            onDragStart = { at ->
                // Leave the edges to the system's swipe gestures.
                active = at.y > edge && at.y < size.height - edge
                if (active) {
                    hud.begin()
                    start = hud.fractionNow()
                    travelled = 0f
                }
            },
            onDragEnd = { hud.end() },
            onDragCancel = { hud.end() },
        ) { change, amount ->
            if (active) {
                change.consume()
                travelled -= amount
                hud.set(start + travelled / (size.height * 0.7f))
            }
        }
    }

@Composable
internal fun VideoGestureFeedback(
    hud: VolumeHud,
    seek: DoubleTapSeek,
) {
    var volumeShown by remember { mutableStateOf(false) }
    LaunchedEffect(hud.holding) {
        if (hud.holding) {
            volumeShown = true
        } else {
            delay(700)
            volumeShown = false
        }
    }
    val seekAlpha = remember { Animatable(0f) }
    val seenTick = remember { seek.tick }
    LaunchedEffect(seek.tick) {
        if (seek.tick == seenTick) return@LaunchedEffect
        seekAlpha.snapTo(1f)
        delay(ChainWindowMs)
        seekAlpha.animateTo(0f, tween(220))
    }
    Box(Modifier.fillMaxSize()) {
        if (volumeShown) VolumePill(hud.fraction, Modifier.align(Alignment.TopCenter).padding(top = 28.dp))
        if (seekAlpha.value > 0.01f) {
            SeekIndicator(
                side = seek.side,
                seconds = seek.seconds,
                wave = 1f,
                modifier =
                    Modifier
                        .align(BiasAlignment(if (seek.side < 0) -0.6f else 0.6f, 0f))
                        .graphicsLayer { alpha = seekAlpha.value },
            )
        }
    }
}

private fun Modifier.turnedSideways(): Modifier =
    layout { measurable, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val placeable = measurable.measure(Constraints.fixed(h, w))
        layout(w, h) { placeable.placeWithLayer((w - h) / 2, (h - w) / 2) { rotationZ = 90f } }
    }

@Composable
internal fun ImmersiveVideoGestures(
    rotated: Boolean,
    gesturesOn: Boolean,
    hud: VolumeHud,
    seek: DoubleTapSeek,
    onSeekBy: (direction: Int) -> Unit,
    onTap: () -> Unit,
) {
    val tap by rememberUpdatedState(onTap)
    val seekBy by rememberUpdatedState(onSeekBy)
    Box(
        Modifier
            .fillMaxSize()
            .then(if (rotated) Modifier.turnedSideways() else Modifier)
            .pointerInput(gesturesOn) {
                detectTapGestures(
                    onTap = { tap() },
                    onDoubleTap =
                        if (gesturesOn) {
                            { at -> seekBy(if (at.x < size.width / 2f) -1 else 1) }
                        } else {
                            null
                        },
                )
            }.then(if (gesturesOn) Modifier.videoVolumeDrag(hud) else Modifier),
    ) {
        VideoGestureFeedback(hud, seek)
    }
}
