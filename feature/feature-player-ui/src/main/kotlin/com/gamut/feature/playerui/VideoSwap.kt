package com.gamut.feature.playerui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.LocalPlayerDock
import com.gamut.core.designsystem.PlayerDock
import com.gamut.core.designsystem.artCandidates
import com.gamut.core.player.VideoStream
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private const val LEAVE_MS = 150
private const val ARRIVE_MS = 320
private const val LAND_MS = 150

private const val SETTLE_FRAMES = 14
private const val QUIET_FRAMES = 2
private const val PICTURE_PX = 900
private const val FADE_STOPS = 8

private val Travel = GamutMotion.springOf(response = 0.5f, threshold = 0.002f)

internal data class PicturePose(
    val rect: Rect,
    val cornerPx: Float = 0f,
    val fadeFraction: Float = 0f,
    val fade: Float = 0f,
    val frame: Float = 0f,
    val alpha: Float = 1f,
    val behindPage: Boolean = false,
)

internal fun between(
    from: PicturePose,
    to: PicturePose,
    t: Float,
): PicturePose {
    val shade = t.coerceIn(0f, 1f)
    return PicturePose(
        rect =
            Rect(
                lerp(from.rect.left, to.rect.left, t),
                lerp(from.rect.top, to.rect.top, t),
                lerp(from.rect.right, to.rect.right, t),
                lerp(from.rect.bottom, to.rect.bottom, t),
            ),
        cornerPx = lerp(from.cornerPx, to.cornerPx, shade),
        fadeFraction = maxOf(from.fadeFraction, to.fadeFraction),
        fade = lerp(from.fade, to.fade, shade),
        frame = lerp(from.frame, to.frame, ((shade - 0.1f) / 0.6f).coerceIn(0f, 1f)),
        alpha = lerp(from.alpha, to.alpha, shade),
        behindPage = to.behindPage,
    )
}

internal class VideoFrame {
    var take: (() -> ImageBitmap?)? = null
}

internal class PictureFlight(
    private val from: PicturePose,
    val frame: Painter?,
    shownAtOnce: Boolean,
) {
    val progress = Animatable(0f)
    val shown = Animatable(if (shownAtOnce) 1f else 0f)
    var target: () -> PicturePose? = { null }
    private var heading: PicturePose? = null

    fun pose(): PicturePose {
        val t = progress.value
        target()?.let { heading = it }
        return heading?.let { between(from, it, t) } ?: from
    }
}

@Stable
internal class VideoSwap(
    private val dock: PlayerDock?,
) {
    var showsVideo by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set

    var lent by mutableStateOf(false)
        private set
    var flight by mutableStateOf<PictureFlight?>(null)
        private set

    var mayStart by mutableStateOf(true)
        private set
    val page = Animatable(1f)
    val frame = VideoFrame()

    var lastStream: VideoStream? = null

    var videoPose: () -> PicturePose? = { null }
    var clearVideoPose: () -> Unit = {}

    private fun musicPose(): PicturePose? =
        dock?.playerArtSpot()?.let {
            PicturePose(it.rect, it.cornerPx, it.fadeFraction, if (it.fadeFraction > 0f) 1f else 0f)
        }

    private fun lend(on: Boolean) {
        lent = on
        dock?.artLent = on
    }

    fun reset() {
        lend(false)
        flight = null
        busy = false
        mayStart = true
    }

    suspend fun go(
        toVideo: Boolean,
        animated: Boolean,
        streamReady: () -> Boolean,
    ) {
        if (!animated) {
            reset()
            showsVideo = toVideo
            page.snapTo(1f)
            return
        }
        val flips = toVideo != showsVideo
        if (!flips && !busy) return
        busy = true
        val carried = flight
        val from = carried?.pose() ?: startingPose(flips)
        val picture = carried?.frame ?: from?.takeIf { showsVideo }?.let { frame.take?.invoke() }?.let(::BitmapPainter)
        val start = from?.let { if (carried == null && picture != null) it.copy(frame = 1f) else it }
        val carries = start != null && (carried != null || !start.behindPage || picture != null)
        val next = if (carries) PictureFlight(start!!.copy(behindPage = false), picture, carried != null || !start.behindPage) else null
        flight = next
        lend(next != null)
        if (flips) {
            coroutineScope {
                launch { page.animateTo(0f, tween(LEAVE_MS)) }
                launch { next?.shown?.animateTo(1f, tween(LEAVE_MS)) }
            }
            mayStart = !toVideo || streamReady()
            if (toVideo) clearVideoPose()
            showsVideo = toVideo
            repeat(QUIET_FRAMES) { withFrameNanos {} }
        }
        val goal = if (toVideo) videoPose else ::musicPose
        var waited = 0
        while (next != null && goal() == null && waited++ < SETTLE_FRAMES) withFrameNanos {}
        coroutineScope {
            launch { page.animateTo(1f, tween(ARRIVE_MS)) }
            if (next != null) {
                launch {
                    if (goal() != null) {
                        next.target = goal
                        next.progress.animateTo(1f, Travel)
                    }
                    lend(false)
                    next.shown.animateTo(0f, tween(LAND_MS))
                }
            }
        }
        reset()
    }

    private fun startingPose(flips: Boolean): PicturePose? =
        when {
            !flips -> null
            showsVideo -> videoPose()?.copy(alpha = 1f)
            else -> musicPose()
        }
}

@Composable
internal fun rememberVideoSwap(): VideoSwap {
    val dock = LocalPlayerDock.current
    val swap = remember(dock) { VideoSwap(dock) }
    DisposableEffect(swap) { onDispose { swap.reset() } }
    return swap
}

@Composable
internal fun SwapPicture(
    swap: VideoSwap,
    coverUrl: String?,
    active: Boolean,
) {
    val cover = if (active) rememberReadyCover(coverUrl) else null
    val flight = swap.flight ?: return
    val path = remember { Path() }
    val origin = remember { Origin() }
    Canvas(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin.at = it.positionInRoot() }
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                alpha = flight.shown.value
            },
    ) {
        val pose = flight.pose()
        val rect = pose.rect.translate(-origin.at.x, -origin.at.y)
        if (rect.width < 1f || rect.height < 1f || pose.alpha < 0.005f) return@Canvas
        path.reset()
        path.addRoundRect(RoundRect(rect, CornerRadius(pose.cornerPx.coerceAtLeast(0f))))
        clipPath(path) {
            if (cover != null && pose.frame < 1f) drawFilling(cover, rect, pose.alpha)
            if (flight.frame != null && pose.frame > 0f) drawFilling(flight.frame, rect, pose.alpha * pose.frame)
            if (pose.fade > 0.005f && pose.fadeFraction > 0f) {
                drawRect(
                    Brush.verticalGradient(
                        colorStops =
                            Array(FADE_STOPS + 1) { i ->
                                val x = i / FADE_STOPS.toFloat()
                                x to Color.Black.copy(alpha = 1f - pose.fade * x * x * (3f - 2f * x))
                            },
                        startY = rect.bottom - rect.height * pose.fadeFraction,
                        endY = rect.bottom,
                    ),
                    topLeft = rect.topLeft,
                    size = rect.size,
                    blendMode = BlendMode.DstIn,
                )
            }
        }
    }
}

private class Origin {
    var at = Offset.Zero
}

private fun DrawScope.drawFilling(
    painter: Painter,
    rect: Rect,
    alpha: Float,
) {
    val own = painter.intrinsicSize
    val scale = if (own.isSpecified && own.width > 0f && own.height > 0f) maxOf(rect.width / own.width, rect.height / own.height) else 0f
    val size = if (scale > 0f) Size(own.width * scale, own.height * scale) else rect.size
    translate(rect.center.x - size.width / 2f, rect.center.y - size.height / 2f) {
        with(painter) { draw(size, alpha) }
    }
}

@Composable
private fun rememberReadyCover(url: String?): Painter {
    val context = LocalContext.current
    val addresses = remember(url) { artCandidates(url) }
    var attempt by remember(url) { mutableIntStateOf(0) }
    val request =
        remember(addresses, attempt) {
            ImageRequest
                .Builder(context)
                .data(addresses.getOrNull(attempt))
                .size(PICTURE_PX)
                .build()
        }
    return rememberAsyncImagePainter(
        model = request,
        onState = { if (it is AsyncImagePainter.State.Error && attempt < addresses.lastIndex) attempt++ },
    )
}
