package com.gamut.feature.playerui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import com.gamut.core.designsystem.ArtImage
import com.gamut.core.designsystem.LocalPlayerMotion
import com.gamut.core.designsystem.TablerIcons
import com.gamut.feature.playerui.components.DepthIcon
import com.gamut.feature.playerui.components.DoubleTapSeek
import com.gamut.feature.playerui.components.VolumeHud
import com.gamut.feature.playerui.components.bounceTap
import com.gamut.feature.playerui.components.formatTime
import kotlinx.coroutines.delay

private const val CONTROLS_STAY_MS = 3_200L
private val PullToExpand = 44.dp
private const val FLICK_TO_EXPAND = 1_100f

@Composable
internal fun WatchControls(
    stillUrl: String?,
    ready: Boolean,
    isPlaying: Boolean,
    loading: Boolean,
    progress: () -> Float,
    positionMs: () -> Long,
    durationMs: Long,
    onScrub: (Float?) -> Unit,
    onSeekFraction: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    onMore: () -> Unit,
    gesturesOn: Boolean,
    hud: VolumeHud,
    seek: DoubleTapSeek,
    onSeekBy: (direction: Int) -> Unit,
    playModifier: Modifier = Modifier,
) {
    var shown by remember { mutableStateOf(true) }
    var touches by remember { mutableIntStateOf(0) }
    var scrubbing by remember { mutableStateOf(false) }
    val seekBy by rememberUpdatedState(onSeekBy)
    LaunchedEffect(shown, isPlaying, ready, scrubbing, touches) {
        if (shown && isPlaying && ready && !scrubbing) {
            delay(CONTROLS_STAY_MS)
            shown = false
        }
    }
    val visibility by animateFloatAsState(if (shown) 1f else 0f, tween(200), label = "watch-controls")
    val still by animateFloatAsState(if (ready) 0f else 1f, tween(420), label = "watch-still")

    Box(
        Modifier
            .fillMaxSize()
            .watchPull(onExpand)
            .then(if (gesturesOn) Modifier.videoVolumeDrag(hud) else Modifier)
            .pointerInput(gesturesOn) {
                detectTapGestures(
                    onDoubleTap = if (gesturesOn) ({ at -> seekBy(if (at.x < size.width / 2f) -1 else 1) }) else null,
                    onTap = {
                        shown = !shown
                        touches++
                    },
                )
            },
    ) {
        if (still > 0.01f) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = still }) {
                ArtImage(stillUrl, Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
            }
        }
        if (visibility > 0.01f) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = visibility }) {
                Box(Modifier.fillMaxSize().background(Shade))
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
                        .padding(4.dp),
                ) {
                    DepthIcon(TablerIcons.ChevronDown, "Close player", Modifier.bounceTap(onClick = onClose).padding(10.dp), size = 24.dp)
                    Box(Modifier.weight(1f))
                    DepthIcon(TablerIcons.MoreVertical, "More", Modifier.bounceTap(onClick = onMore).padding(10.dp), size = 24.dp)
                }
                MeshTransport(
                    isPlaying = isPlaying,
                    loading = loading,
                    onPrevious = {
                        touches++
                        onPrevious()
                    },
                    onTogglePlay = {
                        touches++
                        onTogglePlay()
                    },
                    onNext = {
                        touches++
                        onNext()
                    },
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.72f),
                    playModifier = playModifier,
                )
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 14.dp, end = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WatchTime(positionMs, durationMs, Modifier.weight(1f))
                        DepthIcon(TablerIcons.Expand, "Full screen", Modifier.bounceTap(onClick = onExpand).padding(10.dp), size = 20.dp)
                    }
                    Box(Modifier.padding(end = 10.dp)) {
                        MeshScrubber(
                            progress = progress,
                            onScrub = {
                                scrubbing = it != null
                                onScrub(it)
                            },
                            onSeekFraction = {
                                touches++
                                onSeekFraction(it)
                            },
                        )
                    }
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(2.5.dp)
                .graphicsLayer { alpha = 1f - visibility }
                .drawBehind {
                    drawRect(Color.White.copy(alpha = 0.25f))
                    drawRect(Color.White, size = Size(size.width * progress().coerceIn(0f, 1f), size.height))
                },
        )
        VideoGestureFeedback(hud, seek)
    }
}

private val Shade =
    Brush.verticalGradient(
        0f to Color.Black.copy(alpha = 0.5f),
        0.35f to Color.Black.copy(alpha = 0.22f),
        0.6f to Color.Black.copy(alpha = 0.26f),
        1f to Color.Black.copy(alpha = 0.66f),
    )

@Composable
private fun WatchTime(
    positionMs: () -> Long,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    val second by remember(positionMs) { derivedStateOf { positionMs() / 1_000 } }
    Text(
        "${formatTime(second * 1_000)} / ${formatTime(durationMs)}",
        color = Color.White.copy(alpha = 0.92f),
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
private fun Modifier.watchPull(onExpand: () -> Unit): Modifier {
    val motion = LocalPlayerMotion.current
    val expand by rememberUpdatedState(onExpand)
    val far = with(LocalDensity.current) { PullToExpand.toPx() }
    val pull = remember { Pull() }
    return draggable(
        orientation = Orientation.Vertical,
        state =
            rememberDraggableState { delta ->
                pull.travelled += delta
                if (motion != null && (pull.carrying || pull.travelled > 0f)) {
                    pull.carrying = true
                    motion.dragBy(delta)
                }
            },
        onDragStarted = { pull.reset() },
        onDragStopped = { velocity ->
            val carried = pull.carrying
            val up = -pull.travelled
            pull.reset()
            if (carried) {
                motion?.release(velocity)
            } else if (up > far || velocity < -FLICK_TO_EXPAND) {
                expand()
            }
        },
    )
}

private class Pull {
    var travelled = 0f
    var carrying = false

    fun reset() {
        travelled = 0f
        carrying = false
    }
}
