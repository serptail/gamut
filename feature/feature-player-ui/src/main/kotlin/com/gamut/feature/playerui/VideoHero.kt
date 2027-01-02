package com.gamut.feature.playerui

import android.content.Context
import android.content.ContextWrapper
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.os.Build
import android.util.Log
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.gamut.core.model.PlaybackState
import com.gamut.core.model.Track
import com.gamut.core.player.MusicPlayer
import com.gamut.core.player.VideoStream
import com.gamut.core.player.VideoStreamProvider
import com.gamut.core.player.VideoSyncPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

private const val HeroAspect = 16f / 9f

private const val MAX_VIDEO_REFRESHES = 3

private const val FIRST_FRAME_TIMEOUT_MS = 12_000L

private const val MinTextureAlpha = 0.01f

internal enum class HeroMode {
    Backdrop,

    Rotated,

    Boxed,
}

private const val RotatedDegrees = 90f

private const val FRAME_WIDTH = 640

private const val HeroFadeFraction = 0f

internal class VideoSource(
    val stream: State<VideoStream?>,
    val resolving: State<Boolean>,
    val missing: State<Boolean>,
    val refresh: () -> Boolean,
)

@Composable
internal fun rememberVideoSource(
    track: Track?,
    provider: VideoStreamProvider?,
    enabled: Boolean,
    active: Boolean,
): VideoSource {
    val key = track?.let { it.isrc.ifBlank { "${it.title}|${it.artist}" } }
    val stream = remember(key) { mutableStateOf<VideoStream?>(null) }
    val resolving = remember(key) { mutableStateOf(false) }
    val missing = remember(key) { mutableStateOf(false) }
    var refreshes by remember(key) { mutableIntStateOf(0) }
    LaunchedEffect(key, provider, enabled, active, refreshes) {
        val t = track
        if (!enabled || provider == null || t == null) {
            stream.value = null
            missing.value = false
            return@LaunchedEffect
        }
        if (!active) return@LaunchedEffect
        if (stream.value != null && refreshes == 0) return@LaunchedEffect
        resolving.value = true
        try {
            stream.value = provider.resolve(t, forceRefresh = refreshes > 0)
            missing.value = stream.value == null
        } finally {
            resolving.value = false
        }
    }
    return remember(key) {
        VideoSource(stream, resolving, missing) {
            if (refreshes < MAX_VIDEO_REFRESHES) {
                refreshes++
                true
            } else {
                stream.value = null
                missing.value = true
                false
            }
        }
    }
}

@Composable
internal fun VideoHero(
    stream: VideoStream,
    player: MusicPlayer,
    active: Boolean,
    speed: Float,
    onFailed: () -> Boolean,
    modifier: Modifier = Modifier,
    onRendered: () -> Unit = {},
    mode: HeroMode = HeroMode.Backdrop,
    fit: () -> Float = { 0f },
    frame: VideoFrame? = null,
) {
    val context = LocalContext.current
    val sync = remember { VideoSyncPlayer(context) }
    DisposableEffect(sync) { onDispose { sync.release() } }

    val foreground = rememberVideoForeground()
    val allowPlay by rememberUpdatedState(foreground && active)
    val currentSpeed by rememberUpdatedState(speed)
    val aspect by sync.videoAspect.collectAsStateWithLifecycle()
    val rendered by sync.rendered.collectAsStateWithLifecycle()
    val failed by sync.failed.collectAsStateWithLifecycle()
    val reportFailed by rememberUpdatedState(onFailed)
    val reportRendered by rememberUpdatedState(onRendered)
    var textureView by remember { mutableStateOf<TextureView?>(null) }

    DisposableEffect(frame, mode) {
        val take: () -> ImageBitmap? = {
            textureView?.takeIf { sync.rendered.value && it.isAvailable && it.width > 0 }?.let { texture ->
                val small = texture.getBitmap(FRAME_WIDTH, (FRAME_WIDTH * texture.height / texture.width).coerceAtLeast(1))
                val turn = Matrix().apply { postRotate(RotatedDegrees) }
                when {
                    small == null -> null
                    mode == HeroMode.Rotated -> Bitmap.createBitmap(small, 0, 0, small.width, small.height, turn, true).asImageBitmap()
                    else -> small.asImageBitmap()
                }
            }
        }
        frame?.take = take
        onDispose { if (frame?.take === take) frame?.take = null }
    }
    LaunchedEffect(stream.url) {
        sync.load(stream, startMs = player.currentPositionMs().coerceAtLeast(0L))
        var waited = 0L
        while (waited < FIRST_FRAME_TIMEOUT_MS) {
            delay(500L)
            if (sync.rendered.value || sync.failed.value) return@LaunchedEffect
            if (allowPlay) waited += 500L
        }
        Log.w("GamutVideo", "no first frame within ${FIRST_FRAME_TIMEOUT_MS}ms (${stream.profileId ?: "newpipe"}); trying another client")
        reportFailed()
    }
    LaunchedEffect(foreground, active) { Log.d("GamutVideo", "hero gate foreground=$foreground active=$active") }
    LaunchedEffect(failed) { if (failed) reportFailed() }
    LaunchedEffect(rendered) { if (rendered) reportRendered() }

    LaunchedEffect(sync) {
        while (isActive) {
            val playing = player.playbackState.value is PlaybackState.Playing && !player.awaitingAudio.value
            sync.sync(player.currentPositionMs(), playing, currentSpeed, allowPlay)
            delay(VideoSyncPlayer.SYNC_INTERVAL_MS)
        }
    }

    val alpha by animateFloatAsState(if (rendered) 1f else 0f, tween(durationMillis = 600), label = "videoHeroAlpha")

    val shownAspect = if (aspect > 0f) aspect else HeroAspect
    Box(
        modifier.clipToBounds().then(if (mode == HeroMode.Boxed) Modifier.background(Color.Black) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { viewContext ->
                val texture =
                    TextureView(viewContext).apply {
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        isOpaque = false
                        this.alpha = MinTextureAlpha
                        sync.attach(this)
                        val delegate = surfaceTextureListener
                        surfaceTextureListener =
                            object : TextureView.SurfaceTextureListener {
                                private var replacing = false

                                override fun onSurfaceTextureAvailable(
                                    surface: SurfaceTexture,
                                    width: Int,
                                    height: Int,
                                ) {
                                    Log.d("GamutVideo", "surface available ${width}x$height")
                                    delegate?.onSurfaceTextureAvailable(surface, width, height)
                                    if (!replacing) return
                                    replacing = false
                                    sync.repaint()
                                }

                                override fun onSurfaceTextureSizeChanged(
                                    surface: SurfaceTexture,
                                    width: Int,
                                    height: Int,
                                ) {
                                    delegate?.onSurfaceTextureSizeChanged(surface, width, height)
                                }

                                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                    replacing = true
                                    Log.d("GamutVideo", "surface destroyed")
                                    sync.markSurfaceLost()
                                    return delegate?.onSurfaceTextureDestroyed(surface) ?: true
                                }

                                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
                                    delegate?.onSurfaceTextureUpdated(surface)
                                    if (!sync.rendered.value) {
                                        Log.d("GamutVideo", "first frame reached the texture view")
                                        sync.markRendered()
                                    }
                                }
                            }
                    }
                textureView = texture
                FadingBottomFrame(viewContext).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    addView(texture)
                }
            },
            update = { frame ->
                val view = frame.getChildAt(0) as TextureView
                view.alpha = maxOf(alpha, MinTextureAlpha)
                frame.applyFade(view)
            },
            modifier =
                Modifier.layout { measurable, constraints ->
                    val width = constraints.maxWidth
                    val height = if (constraints.hasBoundedHeight) constraints.maxHeight else (width / shownAspect).roundToInt()
                    if (mode == HeroMode.Rotated) {
                        val cover = maxOf(height.toFloat(), width * shownAspect)
                        val contain = minOf(height.toFloat(), width * shownAspect)
                        val coverWidth = cover + (contain - cover) * fit()
                        val w = coverWidth.roundToInt()
                        val h = (coverWidth / shownAspect).roundToInt()
                        val placeable = measurable.measure(Constraints.fixed(w.coerceAtLeast(1), h.coerceAtLeast(1)))
                        layout(width, height) {
                            placeable.placeWithLayer((width - w) / 2, (height - h) / 2) { rotationZ = RotatedDegrees }
                        }
                    } else if (mode == HeroMode.Boxed) {
                        val containWidth = minOf(width.toFloat(), height * shownAspect)
                        val w = containWidth.roundToInt()
                        val h = (containWidth / shownAspect).roundToInt()
                        val placeable = measurable.measure(Constraints.fixed(w.coerceAtLeast(1), h.coerceAtLeast(1)))
                        layout(width, height) { placeable.place((width - w) / 2, (height - h) / 2) }
                    } else {
                        val cover = maxOf(width.toFloat(), height * shownAspect)
                        val contain = minOf(width.toFloat(), height * shownAspect)
                        val coverWidth = cover + (contain - cover) * fit()
                        val w = coverWidth.roundToInt()
                        val h = (coverWidth / shownAspect).roundToInt()
                        val placeable = measurable.measure(Constraints.fixed(w.coerceAtLeast(1), h.coerceAtLeast(1)))
                        layout(width, height) { placeable.place((width - w) / 2, (height - h) / 2) }
                    }
                },
        )
        if (mode != HeroMode.Boxed) Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { this.alpha = alpha * (1f - fit()) }
                .background(
                    if (mode == HeroMode.Rotated) {
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.10f),
                            0.38f to Color.Black.copy(alpha = 0.15f),
                            0.60f to Color.Black.copy(alpha = 0.62f),
                            1f to Color.Black.copy(alpha = 0.90f),
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.50f), Color.Black.copy(alpha = 0.85f)),
                        )
                    },
                ),
        )
    }
}

private fun FadingBottomFrame.applyFade(view: TextureView) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (applied.fadeDiffers(HeroFadeFraction, view.width, view.height)) view.setBottomFade(HeroFadeFraction)
    } else {
        fadeFraction = HeroFadeFraction
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun TextureView.setBottomFade(fraction: Float) {
    val endY = height.toFloat()
    if (fraction <= 0.001f || endY <= 0f) {
        setRenderEffect(null)
        return
    }
    val gradient =
        LinearGradient(
            0f,
            endY * (1f - fraction.coerceAtMost(1f)),
            0f,
            endY,
            android.graphics.Color.BLACK,
            android.graphics.Color.TRANSPARENT,
            Shader.TileMode.CLAMP,
        )
    setRenderEffect(
        RenderEffect.createBlendModeEffect(
            RenderEffect.createOffsetEffect(0f, 0f),
            RenderEffect.createShaderEffect(gradient),
            BlendMode.DST_IN,
        ),
    )
}

private class AppliedLook {
    private var fade = Float.NaN
    private var fadeWidth = -1
    private var fadeHeight = -1

    fun fadeDiffers(
        fraction: Float,
        viewWidth: Int,
        viewHeight: Int,
    ): Boolean {
        if (fraction == fade && viewWidth == fadeWidth && viewHeight == fadeHeight) return false
        fade = fraction
        fadeWidth = viewWidth
        fadeHeight = viewHeight
        return true
    }
}

private class FadingBottomFrame(
    context: Context,
) : FrameLayout(context) {
    val applied = AppliedLook()

    var fadeFraction: Float = 0f
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            if (clamped == field) return
            field = clamped
            gradient = null
            invalidate()
        }

    private val maskPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private var gradient: LinearGradient? = null
    private var gradientHeight = 0

    override fun onSizeChanged(
        w: Int,
        h: Int,
        oldw: Int,
        oldh: Int,
    ) {
        super.onSizeChanged(w, h, oldw, oldh)
        gradient = null
    }

    override fun dispatchDraw(canvas: Canvas) {
        val fade = fadeFraction
        val endY = height.toFloat()
        if (fade <= 0.001f || endY <= 0f) {
            super.dispatchDraw(canvas)
            return
        }
        val shader =
            gradient?.takeIf { gradientHeight == height }
                ?: LinearGradient(
                    0f,
                    endY * (1f - fade),
                    0f,
                    endY,
                    android.graphics.Color.BLACK,
                    android.graphics.Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                ).also {
                    gradient = it
                    gradientHeight = height
                }
        maskPaint.shader = shader
        val layer = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
        super.dispatchDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), maskPaint)
        canvas.restoreToCount(layer)
    }
}

internal fun Modifier.heroLayout(
    bleed: Dp,
    overlap: Dp,
): Modifier =
    layout { measurable, constraints ->
        val extra = bleed.roundToPx()
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth + extra * 2 else constraints.maxWidth
        val placeable = measurable.measure(Constraints(minWidth = width, maxWidth = width))
        val height = (placeable.height - overlap.roundToPx()).coerceAtLeast(0)
        layout(constraints.maxWidth, height) { placeable.place(-extra, 0) }
    }

@Composable
private fun rememberVideoForeground(): Boolean {
    val owner = LocalContext.current.findLifecycleOwner()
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

private tailrec fun Context.findLifecycleOwner(): LifecycleOwner? =
    when (this) {
        is LifecycleOwner -> this
        is ContextWrapper -> baseContext.findLifecycleOwner()
        else -> null
    }
