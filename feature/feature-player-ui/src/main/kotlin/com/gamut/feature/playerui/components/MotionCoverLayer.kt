package com.gamut.feature.playerui.components

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.util.Log
import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamut.core.model.MotionCover
import com.gamut.core.model.MotionCoverProvider
import com.gamut.core.model.Track
import com.gamut.core.player.LoopingCoverPlayer
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val FIRST_FRAME_TIMEOUT_MS = 10_000L

private const val FRAME_SAMPLE_WIDTH = 200

private const val FRAME_GRAB_DELAY_MS = 250L
private const val FRAME_GRAB_ATTEMPTS = 6

private const val MinTextureAlpha = 0.01f

@Composable
internal fun rememberMotionCover(
    track: Track?,
    provider: MotionCoverProvider?,
    active: Boolean,
): State<MotionCover?> {
    val key = track?.let { it.isrc.ifBlank { "${it.title}|${it.artist}" } }
    val cover = remember(key) { mutableStateOf<MotionCover?>(null) }
    LaunchedEffect(key, provider, active) {
        val t = track
        if (provider == null || t == null) {
            cover.value = null
            return@LaunchedEffect
        }
        if (!active || cover.value != null) return@LaunchedEffect
        cover.value = provider.resolve(t)
    }
    return cover
}

@Composable
internal fun MotionCoverLayer(
    cover: MotionCover,
    playing: Boolean,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
    preferTall: Boolean = false,
    verticalBias: Float = 0.5f,
    onFirstFrame: ((Bitmap) -> Unit)? = null,
) {
    val context = LocalContext.current
    val url = cover.urlFor(preferTall)
    val player = remember(url) { LoopingCoverPlayer(context) }
    DisposableEffect(player) { onDispose { player.release() } }

    val foreground = rememberMotionForeground()
    val allowPlay by rememberUpdatedState(playing && foreground)
    val rendered by player.rendered.collectAsStateWithLifecycle()
    val failed by player.failed.collectAsStateWithLifecycle()
    val aspect by player.videoAspect.collectAsStateWithLifecycle()
    val reportFailed by rememberUpdatedState(onFailed)
    val reportFrame by rememberUpdatedState(onFirstFrame)
    val textureView = remember(player) { mutableStateOf<TextureView?>(null) }

    LaunchedEffect(player) { player.load(url) }
    LaunchedEffect(player, playing, foreground) { player.setPlaying(playing && foreground) }
    LaunchedEffect(failed) { if (failed) reportFailed() }
    LaunchedEffect(player) {
        var waited = 0L
        while (waited < FIRST_FRAME_TIMEOUT_MS) {
            delay(500L)
            if (player.rendered.value || player.failed.value) return@LaunchedEffect
            if (allowPlay) waited += 500L
        }
        Log.w("GamutMotionCover", "no first frame within ${FIRST_FRAME_TIMEOUT_MS} ms, keeping the still: $url")
        reportFailed()
    }

    LaunchedEffect(player, rendered) {
        if (!rendered) return@LaunchedEffect
        val report = reportFrame ?: return@LaunchedEffect
        repeat(FRAME_GRAB_ATTEMPTS) {
            delay(FRAME_GRAB_DELAY_MS)
            val frame = textureView.value?.grabFrame(player.videoAspect.value)
            if (frame != null) {
                report(frame)
                return@LaunchedEffect
            }
        }
    }

    val alpha by animateFloatAsState(if (rendered) 1f else 0f, tween(durationMillis = 600), label = "motionCoverAlpha")

    Box(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { viewContext ->
                TextureView(viewContext).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    isOpaque = false
                    this.alpha = MinTextureAlpha
                    textureView.value = this
                    player.attach(this)
                }
            },
            update = { view -> view.alpha = maxOf(alpha, MinTextureAlpha) },
            onRelease = { view ->
                if (textureView.value === view) textureView.value = null
                player.detach(view)
            },
            modifier =
                Modifier.layout { measurable, constraints ->
                    val width = constraints.maxWidth
                    val height = if (constraints.hasBoundedHeight) constraints.maxHeight else width
                    val coverWidth = maxOf(width.toFloat(), height * aspect)
                    val w = coverWidth.roundToInt().coerceAtLeast(1)
                    val h = (coverWidth / aspect).roundToInt().coerceAtLeast(1)
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(width, height) { placeable.place((width - w) / 2, ((height - h) * verticalBias).roundToInt()) }
                },
        )
    }
}

private fun TextureView.grabFrame(aspect: Float): Bitmap? {
    if (!isAvailable || aspect <= 0f) return null
    val w = FRAME_SAMPLE_WIDTH
    val h = (w / aspect).roundToInt().coerceIn(w / 4, w * 4)
    val frame = runCatching { getBitmap(w, h) }.getOrNull() ?: return null
    return if ((frame.getPixel(w / 2, h / 2) ushr 24) == 0) null else frame
}

@Composable
private fun rememberMotionForeground(): Boolean {
    val owner = LocalContext.current.findMotionLifecycleOwner()
    var foreground by remember(owner) {
        mutableStateOf(owner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) ?: true)
    }
    DisposableEffect(owner) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> foreground = true
                    Lifecycle.Event.ON_STOP -> foreground = false
                    else -> Unit
                }
            }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    return foreground
}

private tailrec fun Context.findMotionLifecycleOwner(): LifecycleOwner? =
    when (this) {
        is LifecycleOwner -> this
        is ContextWrapper -> baseContext.findMotionLifecycleOwner()
        else -> null
    }
