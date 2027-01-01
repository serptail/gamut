package com.gamut.feature.playerui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.gamut.core.designsystem.AdaptiveLayout
import com.gamut.core.designsystem.ArtistLine
import com.gamut.core.designsystem.CoverPalette
import com.gamut.core.designsystem.ExplicitMark
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.acrylicSource
import com.gamut.core.designsystem.adaptiveGutter
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.dockArtHide
import com.gamut.core.designsystem.dockArtReport
import com.gamut.core.designsystem.rememberCoverPalette
import com.gamut.core.designsystem.squareArtUrl
import com.gamut.core.model.MotionCover
import com.gamut.core.model.Track
import com.gamut.feature.playerui.components.BouncingText
import com.gamut.feature.playerui.components.DepthIcon
import com.gamut.feature.playerui.components.MotionCoverLayer
import com.gamut.feature.playerui.components.PlayerSpinner
import com.gamut.feature.playerui.components.VolumeHud
import com.gamut.feature.playerui.components.bounceTap
import com.gamut.feature.playerui.components.formatTime
import com.gamut.feature.playerui.components.volumeHudAnchor
import com.gamut.feature.playerui.components.volumeHudHeaderAnchor
import com.gamut.feature.playerui.components.youtubeThumbCandidates
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin
import com.gamut.core.model.RepeatMode as PlaybackRepeatMode
import com.gamut.core.designsystem.wideEdgeMargin
import com.gamut.core.designsystem.isWideLayout

private const val GLOW_LOOP_MS = 22_000f
private const val GLOW_COLORS = 6
private const val BANNER_FRACTION = 0.68f

internal const val BANNER_FADE_FRACTION = 0.75f

private val GlowFloor = Color(0xFF070707)
private val LyricsFloor = Color(0xFF050505)
private val ImmersiveFavorite = Color(0xFFFF4D6D)
private val ActionFill = Color.White.copy(alpha = 0.20f)
private val LyricsActionFill = Color.White.copy(alpha = 0.18f)

internal val BannerMask =
    arrayOf(
        0.00f to Color.Black,
        0.25f to Color.Black,
        0.40f to Color.Black.copy(alpha = 0.94f),
        0.55f to Color.Black.copy(alpha = 0.80f),
        0.70f to Color.Black.copy(alpha = 0.55f),
        0.82f to Color.Black.copy(alpha = 0.30f),
        0.92f to Color.Black.copy(alpha = 0.12f),
        0.97f to Color.Black.copy(alpha = 0.04f),
        1.00f to Color.Transparent,
    )

private val BackdropScrim =
    Brush.verticalGradient(
        0.00f to Color.Black.copy(alpha = 0.25f),
        0.20f to Color.Transparent,
        0.60f to Color.Transparent,
        0.82f to Color.Black.copy(alpha = 0.20f),
        1.00f to Color.Black.copy(alpha = 0.40f),
    )

private val LyricsTopScrim =
    Brush.verticalGradient(
        0.00f to Color.Black.copy(alpha = 0.82f),
        0.16f to Color.Black.copy(alpha = 0.48f),
        0.35f to Color.Transparent,
    )

private val LyricsBottomScrim =
    Brush.verticalGradient(
        0.45f to Color.Transparent,
        0.68f to Color.Black.copy(alpha = 0.50f),
        0.85f to Color.Black.copy(alpha = 0.82f),
        1.00f to Color.Black.copy(alpha = 0.96f),
    )

private class GlowBlob(
    val x0: Float,
    val x1: Float,
    val xPhase: Float,
    val y0: Float,
    val y1: Float,
    val yPhase: Float,
    val r0: Float,
    val r1: Float,
    val rPhase: Float,
    val core: Float,
    val halo: Float,
)

private val GlowBlobs =
    listOf(
        GlowBlob(0.0f, 1.0f, 0.00f, 0.2f, 0.7f, 0.07f, 0.8f, 1.6f, 0.12f, 0.85f, 0.45f),
        GlowBlob(1.0f, 0.0f, 0.20f, 0.4f, 1.0f, 0.25f, 0.7f, 1.5f, 0.18f, 0.80f, 0.40f),
        GlowBlob(0.2f, 0.8f, 0.33f, 0.7f, 0.3f, 0.36f, 0.6f, 1.4f, 0.29f, 0.75f, 0.35f),
        GlowBlob(0.3f, 0.7f, 0.44f, 0.3f, 0.9f, 0.41f, 0.9f, 1.7f, 0.47f, 0.70f, 0.30f),
        GlowBlob(0.5f, 0.2f, 0.55f, 0.5f, 1.0f, 0.51f, 0.7f, 1.5f, 0.58f, 0.65f, 0.25f),
        GlowBlob(0.1f, 0.9f, 0.66f, 0.6f, 0.9f, 0.62f, 0.8f, 1.8f, 0.69f, 0.60f, 0.20f),
    )

private fun swing(
    min: Float,
    max: Float,
    phase: Float,
    t: Float,
): Float = min + (max - min) * ((sin(2f * PI.toFloat() * (t + phase)) + 1f) * 0.5f)

private fun glowTone(color: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[1] = if (hsv[1] < 0.12f) hsv[1].coerceAtMost(0.08f) else (hsv[1] * 1.22f).coerceIn(0f, 1f)
    hsv[2] = hsv[2].coerceIn(0.20f, 0.72f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

internal fun glowColors(palette: CoverPalette): List<Color> {
    val a = glowTone(palette.primary)
    val b = glowTone(palette.secondary)
    val c = glowTone(palette.tertiary)
    return listOf(a, b, c, lerp(a, b, 0.5f), lerp(b, c, 0.5f), lerp(c, a, 0.5f))
}

@Composable
internal fun rememberGlowColors(target: List<Color>): List<Color> {
    val spec = tween<Color>(1200)
    val c0 by animateColorAsState(target[0], spec, label = "immersive-glow-0")
    val c1 by animateColorAsState(target[1], spec, label = "immersive-glow-1")
    val c2 by animateColorAsState(target[2], spec, label = "immersive-glow-2")
    val c3 by animateColorAsState(target[3], spec, label = "immersive-glow-3")
    val c4 by animateColorAsState(target[4], spec, label = "immersive-glow-4")
    val c5 by animateColorAsState(target[5], spec, label = "immersive-glow-5")
    return remember(c0, c1, c2, c3, c4, c5) { listOf(c0, c1, c2, c3, c4, c5) }
}

private fun rotatedGlow(
    colors: List<Color>,
    index: Int,
    t: Float,
): Color {
    val size = colors.size
    val at = index + t * size
    val from = floor(at).toInt() % size
    val to = (from + 1) % size
    return lerp(colors[from], colors[to], at - floor(at))
}

internal class ImmersiveGlowState(
    val colors: List<Color>,
    val onMotionFrame: (Bitmap) -> Unit,
)

@Composable
internal fun rememberImmersiveGlow(
    url: String?,
    motion: MotionCover?,
): ImmersiveGlowState {
    val coverPalette = rememberCoverPalette(url)
    val fallbackGlow = remember(coverPalette) { glowColors(coverPalette) }
    val extracted by rememberImmersiveGlowSource(url, fallback = coverPalette.primary)
    val motionGlow = rememberMotionGlow(motion?.urlFor(preferTall = true), fallback = coverPalette.primary)
    val motionColors by motionGlow.colors
    val colors = rememberGlowColors(motionColors ?: extracted ?: fallbackGlow)
    return ImmersiveGlowState(colors, motionGlow.onFrame)
}

private fun immersiveBannerModel(url: String?): String? = url?.let { youtubeThumbCandidates(it)?.firstOrNull() ?: squareArtUrl(it, 1200) ?: it }

@Composable
internal fun ImmersivePlayerLayer(
    track: Track?,
    rawArt: String?,
    blurArt: String?,
    active: Boolean,
    isPlaying: Boolean,
    live: Boolean,
    loading: Boolean,
    progress: () -> Float,
    positionMs: () -> Long,
    durationMs: Long,
    onScrub: (Float?) -> Unit,
    onSeekFraction: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onArtist: (String) -> Unit,
    lyricsOn: Boolean,
    lyricsState: LyricsState,
    playhead: FlowPlayhead,
    lyricsOpen: Boolean,
    onLyricsOpenChange: (Boolean) -> Unit,
    onSeekToMs: (Long) -> Unit,
    onRetryLyrics: () -> Unit,
    shuffleOn: Boolean,
    repeatMode: PlaybackRepeatMode,
    accent: Color,
    modActive: Boolean,
    onShuffle: () -> Unit,
    onQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRepeat: () -> Unit,
    onMod: () -> Unit,
    onMore: () -> Unit,
    videoSupported: Boolean,
    videoOn: Boolean,
    onToggleVideo: () -> Unit,
    onBack: () -> Unit,
    volumeHud: VolumeHud,
    coverFocus: FocusRequester,
    extras: @Composable () -> Unit,
    highlight: Color = Color.White,
    waveform: FloatArray = FloatArray(0),
    motion: MotionCover? = null,
) {
    val bannerModel = remember(rawArt) { immersiveBannerModel(rawArt) }
    val glowState = rememberImmersiveGlow(blurArt ?: rawArt, motion)
    val glow = glowState.colors
    val lyricsBackdropImage = rememberFullArtworkBlurImage(blurArt, prepare = active)
    val gutter = adaptiveGutter(AdaptiveLayout.PlayerMaxWidth)

    val lyricsT by animateFloatAsState(
        targetValue = if (lyricsOpen) 1f else 0f,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "immersiveLyricsT",
    )
    val scroll = rememberScrollState()
    LaunchedEffect(lyricsOpen) { if (lyricsOpen) scroll.animateScrollTo(0) }
    val scrollPx = remember(scroll) { { scroll.value.toFloat() } }

    var lyricsBackdrop by remember { mutableStateOf(lyricsOpen) }
    LaunchedEffect(lyricsOpen) {
        if (lyricsOpen) {
            lyricsBackdrop = true
        } else {
            delay(460)
            lyricsBackdrop = false
        }
    }

    val trackKey = track?.let { it.isrc.orEmpty() + "|" + it.title }.orEmpty()
    val loaded = lyricsState as? LyricsState.Loaded
    val flowLines = remember(loaded) { loaded?.lines?.toFlowLines(loaded.isSynced) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val height = maxHeight
        val edge = if (isWideLayout()) wideEdgeMargin() else (if (maxWidth < 380.dp) 20.dp else 24.dp) + gutter

        Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - lyricsT }) {
            ImmersiveBackdrop(
                glow = glow,
                bannerModel = bannerModel,
                motion = motion,
                onMotionFrame = glowState.onMotionFrame,
                isPlaying = isPlaying && active,
                dockEnabled = !lyricsOpen,
                scroll = scrollPx,
                volumeHud = volumeHud,
            )
        }
        if (lyricsBackdrop) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = lyricsT }) {
                ImmersiveLyricsBackdrop(image = lyricsBackdropImage, glow = glow)
            }
        }

        Column(Modifier.fillMaxSize().verticalScroll(scroll, enabled = !lyricsOpen)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .height(height)
                    .windowInsetsPadding(WindowInsets.playerStatusBars)
                    .navigationBarsPadding(),
            ) {
                Crossfade(targetState = lyricsOpen, animationSpec = tween(300), label = "immersiveTop") { open ->
                    if (open) {
                        LyricsGrabber(onClick = { onLyricsOpenChange(false) })
                    } else {
                        PlayerPill(onDismiss = onBack, modifier = Modifier.fillMaxWidth())
                    }
                }

                Crossfade(
                    targetState = lyricsOpen,
                    animationSpec = tween(420, easing = FastOutSlowInEasing),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    label = "immersiveMiddle",
                ) { open ->
                    if (open) {
                        SwipeToSkip(onPrevious = onPrevious, onNext = onNext) {
                            LyricsWindow(
                                lyricsState = lyricsState,
                                flowLines = flowLines,
                                trackKey = trackKey,
                                playhead = playhead,
                                isPlaying = live,
                                edge = edge,
                                onSeekToMs = onSeekToMs,
                                onRetry = onRetryLyrics,
                                highlight = highlight,
                            )
                        }
                    } else {
                        Spacer(Modifier.fillMaxSize())
                    }
                }

                Crossfade(targetState = lyricsOpen, animationSpec = tween(300), label = "immersiveBottom") { open ->
                    if (open) {
                        ImmersiveLyricsControls(
                            isPlaying = isPlaying,
                            loading = loading,
                            progress = progress,
                            onScrub = onScrub,
                            onSeekFraction = onSeekFraction,
                            waveform = waveform,
                            onTogglePlay = onTogglePlay,
                            onMore = onMore,
                            onClose = { onLyricsOpenChange(false) },
                            modifier = Modifier.padding(horizontal = edge),
                            highlight = highlight,
                        )
                    } else {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = edge),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.fillMaxWidth().animateContentSize()) {
                                if (lyricsOn) {
                                    when {
                                        flowLines != null && loaded?.isSynced == true -> {
                                            ImmersiveLyricLine(
                                                lines = flowLines,
                                                trackKey = trackKey,
                                                playhead = playhead,
                                                isPlaying = live,
                                                onClick = { onLyricsOpenChange(true) },
                                                highlight = highlight,
                                                modifier = Modifier.padding(bottom = 22.dp),
                                            )
                                        }

                                        flowLines != null -> {
                                            Text(
                                                text = "Lyrics",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color.White.copy(alpha = 0.8f),
                                                modifier =
                                                    Modifier
                                                        .padding(bottom = 22.dp)
                                                        .bounceClickable { onLyricsOpenChange(true) }
                                                        .padding(vertical = 4.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            Box(Modifier.volumeHudHeaderAnchor(volumeHud)) {
                                ImmersiveHeadline(
                                    track = track,
                                    isFavorite = isFavorite,
                                    onToggleFavorite = onToggleFavorite,
                                    onArtist = onArtist,
                                    onMore = onMore,
                                    videoSupported = videoSupported,
                                    videoOn = videoOn,
                                    onToggleVideo = onToggleVideo,
                                )
                            }
                            Spacer(Modifier.height(2.dp))

                            ImmersiveProgress(
                                progress = progress,
                                positionMs = positionMs,
                                durationMs = durationMs,
                                onScrub = onScrub,
                                onSeekFraction = onSeekFraction,
                                waveform = waveform,
                            )
                            Spacer(Modifier.height(16.dp))

                            ImmersiveTransport(
                                isPlaying = isPlaying,
                                loading = loading,
                                onPrevious = onPrevious,
                                onTogglePlay = onTogglePlay,
                                onNext = onNext,
                                playModifier = Modifier.focusRequester(coverFocus),
                            )
                            Spacer(Modifier.height(6.dp))

                            ImmersiveActionRow(
                                shuffleOn = shuffleOn,
                                repeatMode = repeatMode,
                                accent = accent,
                                modActive = modActive,
                                onShuffle = onShuffle,
                                onQueue = onQueue,
                                onAddToPlaylist = onAddToPlaylist,
                                onRepeat = onRepeat,
                                onMod = onMod,
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = edge)) {
                Spacer(Modifier.height(8.dp))
                extras()
                Spacer(Modifier.height(32.dp).navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun ImmersiveBackdrop(
    glow: List<Color>,
    bannerModel: String?,
    motion: MotionCover?,
    onMotionFrame: (Bitmap) -> Unit,
    isPlaying: Boolean,
    dockEnabled: Boolean,
    scroll: () -> Float,
    volumeHud: VolumeHud,
    modifier: Modifier = Modifier,
) {
    var motionFailed by remember(motion?.videoUrl) { mutableStateOf(false) }
    Box(modifier.fillMaxSize().acrylicSource()) {
        ImmersiveGlow(colors = glow, isPlaying = isPlaying)

        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, -scroll().roundToInt()) }
                .volumeHudAnchor(volumeHud)
                .fillMaxWidth()
                .fillMaxHeight(BANNER_FRACTION)
                .dockArtHide(dockEnabled)
                .dockArtReport(
                    model = bannerModel,
                    corner = 0.dp,
                    enabled = dockEnabled,
                    fadeFraction = BANNER_FADE_FRACTION,
                    scrim = true,
                ).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(brush = Brush.verticalGradient(colorStops = BannerMask), blendMode = BlendMode.DstIn)
                },
        ) {
            if (bannerModel != null) {
                AsyncImage(
                    model = bannerModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
                if (motion != null && !motionFailed) {
                    MotionCoverLayer(
                        cover = motion,
                        playing = isPlaying,
                        onFailed = { motionFailed = true },
                        modifier = Modifier.fillMaxSize(),
                        preferTall = true,
                        verticalBias = 0f,
                        onFirstFrame = onMotionFrame,
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.26f), Color.Transparent))),
                )
            }
        }

        Box(Modifier.fillMaxSize().background(BackdropScrim))
    }
}

@Composable
internal fun ImmersiveGlow(
    colors: List<Color>,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            phase.floatValue = (phase.floatValue + (now - last) / (GLOW_LOOP_MS * 1_000_000f)) % 1f
            last = now
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val t = phase.floatValue
        val w = size.width
        val h = size.height
        drawRect(GlowFloor)
        GlowBlobs.forEachIndexed { index, blob ->
            val color = rotatedGlow(colors, index, t)
            drawRect(
                brush =
                    Brush.radialGradient(
                        colors = listOf(color.copy(alpha = blob.core), color.copy(alpha = blob.halo), Color.Transparent),
                        center = Offset(w * swing(blob.x0, blob.x1, blob.xPhase, t), h * swing(blob.y0, blob.y1, blob.yPhase, t)),
                        radius = w * swing(blob.r0, blob.r1, blob.rPhase, t),
                    ),
            )
        }
    }
}

@Composable
private fun ImmersiveLyricsBackdrop(
    image: ImageBitmap?,
    glow: List<Color>,
    modifier: Modifier = Modifier,
) {
    val wash =
        remember(glow) {
            Brush.verticalGradient(
                listOf(
                    glow[0].copy(alpha = 0.88f),
                    glow[1].copy(alpha = 0.76f),
                    glow[2].copy(alpha = 0.96f),
                ),
            )
        }
    Box(modifier.fillMaxSize().acrylicSource().background(LyricsFloor)) {
        Crossfade(targetState = image, animationSpec = tween(700), label = "immersiveLyricsArt") { bitmap ->
            if (bitmap != null) {
                Image(
                    painter = remember(bitmap) { BitmapPainter(bitmap) },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.65f,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Box(Modifier.fillMaxSize().background(wash))
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.16f)))
        Box(Modifier.fillMaxSize().background(LyricsTopScrim))
        Box(Modifier.fillMaxSize().background(LyricsBottomScrim))
    }
}

@Composable
private fun LyricsGrabber(onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .semantics { contentDescription = "Close lyrics" }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    )
}

@Composable
private fun SwipeToSkip(
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var total by remember { mutableFloatStateOf(0f) }
    val minPx = with(LocalDensity.current) { 50.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    val previous by rememberUpdatedState(onPrevious)
    val next by rememberUpdatedState(onNext)
    Box(
        modifier
            .fillMaxSize()
            .pointerInput(minPx) {
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragCancel = { total = 0f },
                    onHorizontalDrag = { _, amount -> total += amount },
                    onDragEnd = {
                        if (total > minPx) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            previous()
                        } else if (total < -minPx) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            next()
                        }
                        total = 0f
                    },
                )
            },
    ) {
        content()
    }
}

@Composable
private fun ImmersiveLyricsControls(
    isPlaying: Boolean,
    loading: Boolean,
    progress: () -> Float,
    onScrub: (Float?) -> Unit,
    onSeekFraction: (Float) -> Unit,
    waveform: FloatArray,
    onTogglePlay: () -> Unit,
    onMore: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    highlight: Color = Color.White,
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 14.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(60.dp).bounceTap(onClick = onTogglePlay), contentAlignment = Alignment.Center) {
                PlayPauseGlyph(isPlaying = isPlaying, loading = loading, iconSize = 42.dp, spinnerSize = 30.dp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            MeshScrubber(
                progress = progress,
                onScrub = onScrub,
                onSeekFraction = onSeekFraction,
                modifier = Modifier.weight(1f),
                restHeight = 8.dp,
                activeHeight = 8.dp,
                hitHeight = 28.dp,
                trackColor = Color.White.copy(alpha = 0.28f),
                fillColor = Color.White.copy(alpha = 0.94f),
                waveform = waveform,
            )
            Spacer(Modifier.width(10.dp))
            TranslateButton(glow = highlight)
            LyricsHeaderButton(TablerIcons.Dots, "More", onMore)
            Spacer(Modifier.width(4.dp))
            LyricsHeaderButton(TablerIcons.Close, "Close lyrics", onClose)
        }
    }
}

@Composable
private fun LyricsHeaderButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(Modifier.size(48.dp).bounceTap(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(LyricsActionFill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun ImmersiveLyricLine(
    lines: List<FlowLine>,
    trackKey: String,
    playhead: FlowPlayhead,
    isPlaying: Boolean,
    onClick: () -> Unit,
    highlight: Color,
    modifier: Modifier = Modifier,
) {
    val clock = rememberFlowClock(trackKey, playhead, isPlaying)
    val index by remember(lines) { derivedStateOf { lines.indexOfLast { it.timeMs <= clock.longValue } } }
    val current = lines.getOrNull(index)
    val text = current?.text?.trim().orEmpty()
    val style =
        MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            lineHeight = 22.sp,
            shadow = Shadow(color = Color.Black.copy(alpha = 0.35f), offset = Offset(0f, 1.5f), blurRadius = 6f),
        )
    Box(modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.BottomStart) {
        AnimatedVisibility(
            visible = text.isNotEmpty(),
            enter = fadeIn(tween(250)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
                contentAlignment = Alignment.BottomStart,
            ) {
                AnimatedContent(
                    targetState = index to current,
                    transitionSpec = {
                        (slideInVertically(tween(250)) { it / 3 } + fadeIn(tween(250))) togetherWith
                            (slideOutVertically(tween(250)) { -it / 3 } + fadeOut(tween(200)))
                    },
                    label = "immersiveLyricLine",
                ) { (_, item) ->
                    val itemText = item?.text?.trim().orEmpty()
                    if (item != null && item.isWordSynced && itemText.isNotEmpty()) {
                        val original = item.original
                        Column(Modifier.fillMaxWidth()) {
                            SweptFlowLine(
                                line = item,
                                clock = clock,
                                style = flowVoiceStyle(style, item.text),
                                dimAlpha = UNSUNG_ALPHA_STRIP,
                                color = highlight,
                                dimColor = Color.White,
                                maxLines = if (original != null) 1 else 2,
                                overflow = TextOverflow.Ellipsis,
                                rise = false,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            original?.let {
                                OriginalVoice(
                                    line = it,
                                    clock = clock,
                                    style = style.copy(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
                                    sung = !it.isWordSynced,
                                    synced = true,
                                    highlight = highlight,
                                    centered = false,
                                    maxLines = 1,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxWidth()) {
                            Text(
                                text = itemText,
                                style = style,
                                color = Color.White,
                                maxLines = if (item?.original != null) 1 else 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            item?.original?.let {
                                Text(
                                    text = it.text,
                                    style = style.copy(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
                                    color = Color.White.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImmersiveHeadline(
    track: Track?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onArtist: (String) -> Unit,
    onMore: () -> Unit,
    videoSupported: Boolean,
    videoOn: Boolean,
    onToggleVideo: () -> Unit,
) {
    val artist = track?.artist.orEmpty()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                ExplicitMark(track?.isExplicit, Color.White.copy(alpha = 0.65f), size = 16.dp)
                BouncingText(
                    text = track?.title.orEmpty(),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.5.sp, fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.width(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (videoSupported) {
                    VideoAudioToggle(videoOn = videoOn, onToggle = onToggleVideo)
                }
                ActionCircle(TablerIcons.MoreVertical, "More", onMore)
                ActionCircle(
                    icon = if (isFavorite) TablerIcons.HeartFilled else TablerIcons.Heart,
                    description = if (isFavorite) "Remove from favorites" else "Add to favorites",
                    onClick = onToggleFavorite,
                    tint = if (isFavorite) ImmersiveFavorite else Color.White,
                )
            }
        }
        ArtistLine(artist, track?.album, onArtist, stackSize = 20.dp) { m ->
            Box(m) {
                BouncingText(
                    text = artist,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                    color = Color.White.copy(alpha = 0.72f),
                )
            }
        }
    }
}

@Composable
private fun ActionCircle(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    Box(
        Modifier.size(36.dp).bounceTap(onClick = onClick).clip(CircleShape).background(ActionFill),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ImmersiveProgress(
    progress: () -> Float,
    positionMs: () -> Long,
    durationMs: Long,
    onScrub: (Float?) -> Unit,
    onSeekFraction: (Float) -> Unit,
    waveform: FloatArray,
) {
    Column(Modifier.fillMaxWidth()) {
        MeshScrubber(
            progress = progress,
            onScrub = onScrub,
            onSeekFraction = onSeekFraction,
            restHeight = 10.dp,
            activeHeight = 16.dp,
            hitHeight = 28.dp,
            trackColor = Color.White.copy(alpha = 0.28f),
            fillColor = Color.White.copy(alpha = 0.88f),
            waveform = waveform,
        )
        Spacer(Modifier.height(4.dp))
        ImmersiveTimeRow(positionMs, durationMs)
    }
}

@Composable
private fun ImmersiveTimeRow(
    position: () -> Long,
    durationMs: Long,
) {
    val elapsedSecond by remember(position) { derivedStateOf { position() / 1_000 } }
    val style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(formatTime(elapsedSecond * 1_000), color = Color.White, style = style, maxLines = 1)
        Box(Modifier.weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) { QualityTagRow() }
        Text(
            text = if (durationMs > 0L) "-" + formatTime((durationMs - elapsedSecond * 1_000).coerceAtLeast(0L)) else "",
            color = Color.White,
            style = style,
            maxLines = 1,
        )
    }
}

@Composable
private fun ImmersiveTransport(
    isPlaying: Boolean,
    loading: Boolean,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    playModifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Box(Modifier.size(44.dp).bounceTap(onClick = onPrevious), contentAlignment = Alignment.Center) {
                DepthIcon(TablerIcons.TrackPrev, "Previous", size = 30.dp)
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(playModifier.size(60.dp).bounceTap(onClick = onTogglePlay), contentAlignment = Alignment.Center) {
            PlayPauseGlyph(isPlaying = isPlaying, loading = loading, iconSize = 42.dp, spinnerSize = 30.dp)
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Box(Modifier.size(44.dp).bounceTap(onClick = onNext), contentAlignment = Alignment.Center) {
                DepthIcon(TablerIcons.TrackNext, "Next", size = 30.dp)
            }
        }
    }
}

@Composable
private fun PlayPauseGlyph(
    isPlaying: Boolean,
    loading: Boolean,
    iconSize: Dp,
    spinnerSize: Dp,
) {
    if (loading) {
        PlayerSpinner(Modifier.size(spinnerSize), Color.White, 3.dp)
    } else {
        Crossfade(targetState = isPlaying, animationSpec = tween(150), label = "immersive-play-pause") { playing ->
            DepthIcon(
                if (playing) TablerIcons.Pause else TablerIcons.Play,
                if (playing) "Pause" else "Play",
                size = iconSize,
            )
        }
    }
}

@Composable
private fun ImmersiveActionRow(
    shuffleOn: Boolean,
    repeatMode: PlaybackRepeatMode,
    accent: Color,
    modActive: Boolean,
    onShuffle: () -> Unit,
    onQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRepeat: () -> Unit,
    onMod: () -> Unit,
) {
    val idle = Color.White.copy(alpha = 0.85f)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ImmersiveCell {
            DepthIcon(
                TablerIcons.Shuffle,
                if (shuffleOn) "Shuffle on" else "Shuffle off",
                Modifier.bounceTap(onClick = onShuffle).padding(8.dp),
                tint = if (shuffleOn) accent else idle,
                size = ControlIconSize,
            )
        }
        ImmersiveCell {
            DepthIcon(
                TablerIcons.Playlist,
                "Queue",
                Modifier.bounceTap(onClick = onQueue).padding(8.dp),
                tint = idle,
                size = ControlIconSize,
            )
        }
        ImmersiveCell {
            DepthIcon(
                TablerIcons.ListPlus,
                "Add to playlist",
                Modifier.bounceTap(onClick = onAddToPlaylist).padding(8.dp),
                tint = idle,
                size = ControlIconSize,
            )
        }
        ImmersiveCell {
            DepthIcon(
                if (repeatMode == PlaybackRepeatMode.ONE) TablerIcons.RepeatOne else TablerIcons.Repeat,
                when (repeatMode) {
                    PlaybackRepeatMode.OFF -> "Repeat off"
                    PlaybackRepeatMode.ALL -> "Repeat all"
                    PlaybackRepeatMode.ONE -> "Repeat one"
                },
                Modifier.bounceTap(onClick = onRepeat).padding(8.dp),
                tint = if (repeatMode != PlaybackRepeatMode.OFF) accent else idle,
                size = ControlIconSize,
            )
        }
        ImmersiveCell {
            DepthIcon(
                TablerIcons.MagicWand,
                if (modActive) "Mod on" else "Mod",
                Modifier.bounceTap(onClick = onMod).padding(8.dp),
                tint = if (modActive) accent else idle,
                size = ControlIconSize,
            )
        }
    }
}

@Composable
private fun RowScope.ImmersiveCell(content: @Composable () -> Unit) {
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { content() }
}
