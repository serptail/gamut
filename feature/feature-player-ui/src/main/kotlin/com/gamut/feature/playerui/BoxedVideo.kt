package com.gamut.feature.playerui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.unit.Dp
import com.gamut.core.designsystem.ArtImage
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.player.MusicPlayer
import com.gamut.core.player.VideoStream
import com.gamut.feature.playerui.components.DepthIcon
import com.gamut.feature.playerui.components.DoubleTapSeek
import com.gamut.feature.playerui.components.TimeRow
import com.gamut.feature.playerui.components.VolumeHud
import com.gamut.feature.playerui.components.bounceTap
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val BoxAspect = 16f / 9f

private const val ControlsHideMs = 3_500L

private const val SkipMs = 10_000L

internal val BoxCorner = 18.dp

private val OnVideoText =
    Shadow(color = Color.Black.copy(alpha = 0.45f), blurRadius = 8f)

@Composable
internal fun BoxedVideoPlayer(
    stream: VideoStream?,
    player: MusicPlayer,
    active: Boolean,
    speed: Float,
    onFailed: () -> Boolean,
    onRendered: () -> Unit,
    expanded: Boolean,
    slot: () -> Rect?,
    viewportTop: () -> Float,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
    boxCorner: Dp = BoxCorner,
    frame: VideoFrame? = null,
    stillUrl: String? = null,
    playing: Boolean = true,
    controls: @Composable BoxScope.() -> Unit,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val still by animateFloatAsState(if (playing) 0f else 1f, tween(420), label = "video-still")
    val corner by animateFloatAsState(if (expanded) 0f else boxCorner.value, tween(200), label = "boxedVideoCorner")

    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            .graphicsLayer {
                clip = !expanded
                shape = if (expanded) RectangleShape else TopCutShape(viewportTop() - origin.y)
            },
    ) {
        Box(
            if (expanded) {
                Modifier.fillMaxSize()
            } else {
                Modifier.placedOver(slot) { origin }
            },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (expanded) 1f else reveal() }
                    .clip(RoundedCornerShape(corner.dp))
                    .background(Color.Black),
            ) {
                if (stream != null) {
                    VideoHero(
                        stream = stream,
                        player = player,
                        active = active,
                        speed = speed,
                        onFailed = onFailed,
                        onRendered = onRendered,
                        mode = HeroMode.Boxed,
                        modifier = Modifier.fillMaxSize(),
                        frame = frame,
                    )
                }
                if (still > 0.01f) ArtImage(stillUrl, Modifier.fillMaxSize().graphicsLayer { alpha = still })
                controls()
            }
        }
    }
}

private data class TopCutShape(val top: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cut = top.coerceIn(0f, size.height)
        return Outline.Rectangle(Rect(0f, cut, size.width, size.height))
    }
}

private fun Modifier.placedOver(
    slot: () -> Rect?,
    origin: () -> Offset,
): Modifier =
    layout { measurable, constraints ->
        val room = slot()
        if (room == null || room.width < 1f || room.height < 1f) {
            layout(constraints.maxWidth, constraints.maxHeight) {}
        } else {
            val placeable =
                measurable.measure(Constraints.fixed(room.width.roundToInt(), room.height.roundToInt()))
            val from = origin()
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeable.place((room.left - from.x).roundToInt(), (room.top - from.y).roundToInt())
            }
        }
    }

@Composable
internal fun BoxScope.BoxedVideoControls(
    expanded: Boolean,
    isPlaying: Boolean,
    loading: Boolean,
    title: String,
    artist: String,
    progress: () -> Float,
    positionMs: () -> Long,
    durationMs: Long,
    onScrub: (Float?) -> Unit,
    onSeekFraction: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleExpand: () -> Unit,
    gesturesOn: Boolean,
    hud: VolumeHud,
    seek: DoubleTapSeek,
    onSeekBy: (direction: Int) -> Unit,
    lyric: @Composable () -> Unit = {},
) {
    var shown by remember { mutableStateOf(true) }
    var touches by remember { mutableIntStateOf(0) }
    val currentExpanded by rememberUpdatedState(expanded)
    val currentGesturesOn by rememberUpdatedState(gesturesOn)
    val currentSeekBy by rememberUpdatedState(onSeekBy)
    val currentProgress by rememberUpdatedState(progress)
    val currentSeek by rememberUpdatedState(onSeekFraction)
    val currentDuration by rememberUpdatedState(durationMs)

    LaunchedEffect(shown, isPlaying, touches, expanded) {
        if (shown && isPlaying) {
            delay(ControlsHideMs)
            shown = false
        }
    }
    LaunchedEffect(expanded) {
        shown = true
        touches++
    }

    val visibility by animateFloatAsState(if (shown) 1f else 0f, tween(220), label = "boxedVideoControls")

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        shown = !shown
                        touches++
                    },
                    onDoubleTap = { at ->
                        val length = currentDuration
                        if (currentExpanded) {
                            if (currentGesturesOn) currentSeekBy(if (at.x < size.width / 2f) -1 else 1)
                        } else if (length > 0L) {
                            val step = SkipMs.toFloat() / length
                            val direction = if (at.x < size.width / 2f) -1f else 1f
                            currentSeek((currentProgress() + direction * step).coerceIn(0f, 1f))
                        }
                        if (!currentExpanded) shown = true
                        touches++
                    },
                )
            }.then(if (expanded && gesturesOn) Modifier.videoVolumeDrag(hud) else Modifier),
    ) {
        if (visibility > 0.01f) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = visibility }) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.4f)
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent))),
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.5f)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f)))),
                )

                MeshTransport(
                    isPlaying = isPlaying,
                    loading = loading,
                    onPrevious = null,
                    onTogglePlay = {
                        touches++
                        onTogglePlay()
                    },
                    onNext = null,
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth(if (expanded) 0.4f else 0.62f),
                )

                if (expanded) {
                    Row(
                        Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DepthIcon(
                            TablerIcons.Collapse,
                            "Exit full screen",
                            Modifier.bounceTap(onClick = onToggleExpand).padding(8.dp),
                            size = 24.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                title,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, shadow = OnVideoText),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                artist,
                                color = Color.White.copy(alpha = 0.75f),
                                style = MaterialTheme.typography.bodySmall.copy(shadow = OnVideoText),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                            .padding(horizontal = 28.dp)
                            .padding(bottom = 16.dp),
                    ) {
                        MeshScrubber(progress = progress, onScrub = onScrub, onSeekFraction = onSeekFraction)
                        TimeRow(positionMs, durationMs)
                    }
                } else {
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, bottom = 4.dp),
                    ) {
                        Box(Modifier.padding(end = 8.dp)) {
                            MeshScrubber(progress = progress, onScrub = onScrub, onSeekFraction = onSeekFraction)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f).padding(end = 4.dp)) { TimeRow(positionMs, durationMs) }
                            DepthIcon(
                                TablerIcons.Expand,
                                "Full screen",
                                Modifier.bounceTap(onClick = onToggleExpand).padding(8.dp),
                                size = 20.dp,
                            )
                        }
                    }
                }
            }
        }
        if (expanded) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.7f)
                    .padding(bottom = 16.dp + 80.dp * visibility),
            ) { lyric() }
            VideoGestureFeedback(hud, seek)
        }
    }
}

@Composable
internal fun ExpandedVideoWindow(
    enabled: Boolean,
    keepStatusBarHidden: Boolean = false,
) {
    val view = LocalView.current
    val keepStatusHidden by rememberUpdatedState(keepStatusBarHidden)
    DisposableEffect(enabled, view) {
        val activity = view.context.findActivity()
        if (!enabled || activity == null) return@DisposableEffect onDispose {}

        val previous = activity.requestedOrientation
        val controller = WindowCompat.getInsetsController(activity.window, view)
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            activity.requestedOrientation = previous
            controller.show(WindowInsetsCompat.Type.systemBars())
            if (keepStatusHidden) controller.hide(WindowInsetsCompat.Type.statusBars())
        }
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
