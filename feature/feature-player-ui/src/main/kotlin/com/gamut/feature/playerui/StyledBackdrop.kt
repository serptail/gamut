package com.gamut.feature.playerui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmapOrNull
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.gamut.core.designsystem.acrylicSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Immutable
internal class ArtworkBlurSet(
    val soft: ImageBitmap,
    val medium: ImageBitmap,
    val heavy: ImageBitmap,
    val tint: Color,
    val glare: Float,
)

@Composable
internal fun rememberArtworkBlurSet(
    url: String?,
    prepare: Boolean = true,
): ArtworkBlurSet? {
    val context = LocalContext.current
    val held = remember { mutableStateOf<ArtworkBlurSet?>(null) }
    var set by remember(url) { mutableStateOf(url?.let { blurSetCache[it] } ?: held.value) }
    var loadedUrl by remember(url) { mutableStateOf(if (url != null && blurSetCache[url] != null) url else null) }
    LaunchedEffect(set) { held.value = set }

    LaunchedEffect(url, prepare) {
        if (!prepare || url == null || loadedUrl == url) return@LaunchedEffect
        repeat(BLUR_ATTEMPTS) { attempt ->
            if (attempt > 0) delay(BLUR_RETRY_DELAY_MS)
            val request =
                ImageRequest
                    .Builder(context)
                    .data(url)
                    .size(BLUR_SOURCE_PX)
                    .allowHardware(false)
                    .build()
            val bitmap = (context.imageLoader.execute(request) as? SuccessResult)?.drawable?.toBitmapOrNull()
            if (bitmap != null) {
                val built = withContext(Dispatchers.Default) { buildBlurSet(bitmap) }
                blurSetCache[url] = built
                set = built
                loadedUrl = url
                return@LaunchedEffect
            }
        }
    }
    return set
}

@Composable
internal fun StyledBackdrop(
    blur: ArtworkBlurSet?,
    coverGeometry: Boolean,
    artPx: Float,
    fadePx: Float,
    scroll: () -> Float,
    modifier: Modifier = Modifier,
    glow: List<Color>? = null,
    glowPlaying: Boolean = false,
) {
    val glowFade = coverGeometry && glow != null
    var shown by remember { mutableStateOf(blur) }
    var incoming by remember { mutableStateOf<ArtworkBlurSet?>(null) }
    val fade = remember { Animatable(0f) }

    LaunchedEffect(blur) {
        val next = blur ?: return@LaunchedEffect
        incoming?.let { shown = it }
        incoming = null
        if (next === shown) return@LaunchedEffect
        incoming = next
        fade.snapTo(0f)
        fade.animateTo(1f, tween(BACKDROP_FADE_MS, easing = FastOutSlowInEasing))
        shown = next
        incoming = null
    }

    Box(modifier.fillMaxSize().acrylicSource().background(BackdropFloor)) {
        if (glowFade && glow != null) ImmersiveGlow(colors = glow, isPlaying = glowPlaying)
        shown?.let { BackdropLayers(it, coverGeometry, artPx, fadePx, scroll, glowFade = glowFade) }
        incoming?.let {
            BackdropLayers(
                set = it,
                cover = coverGeometry,
                artPx = artPx,
                fadePx = fadePx,
                scroll = scroll,
                glowFade = glowFade,
                modifier = Modifier.graphicsLayer { alpha = fade.value },
            )
        }
    }
}

@Composable
private fun BackdropLayers(
    set: ArtworkBlurSet,
    cover: Boolean,
    artPx: Float,
    fadePx: Float,
    scroll: () -> Float,
    modifier: Modifier = Modifier,
    glowFade: Boolean = false,
) {
    val zoneStart = if (cover) artPx - fadePx else 0f
    val zoneLength = if (cover) fadePx else artPx
    val soft = if (cover) 0.35f to 0.85f else 0f to 0.5f
    val medium = if (cover) 0.6f to 1f else 0.15f to 0.8f

    Box(modifier.fillMaxSize()) {
        if (glowFade) {
            BlurBand(
                image = set.heavy,
                heightPx = artPx,
                maskStartPx = zoneStart,
                maskEndPx = zoneStart + zoneLength,
                scroll = scroll,
            )
        } else {
            Canvas(Modifier.fillMaxSize()) { drawBase(set, cover, artPx, scroll()) }
        }
        BlurBand(
            image = set.medium,
            heightPx = artPx,
            maskStartPx = zoneStart + zoneLength * medium.first,
            maskEndPx = zoneStart + zoneLength * medium.second,
            scroll = if (cover) scroll else NoScroll,
        )
        BlurBand(
            image = set.soft,
            heightPx = artPx,
            maskStartPx = zoneStart + zoneLength * soft.first,
            maskEndPx = zoneStart + zoneLength * soft.second,
            scroll = if (cover) scroll else NoScroll,
        )
        Canvas(Modifier.fillMaxSize()) { drawScrim(set, veil = !glowFade) }
    }
}

@Composable
private fun BlurBand(
    image: ImageBitmap,
    heightPx: Float,
    maskStartPx: Float,
    maskEndPx: Float,
    scroll: () -> Float,
) {
    val heightDp = with(LocalDensity.current) { heightPx.toDp() }
    Box(
        Modifier
            .fillMaxWidth()
            .height(heightDp)
            .graphicsLayer {
                translationY = -scroll()
                compositingStrategy = CompositingStrategy.Offscreen
            }.drawWithContent {
                drawContent()
                drawRect(
                    brush =
                        Brush.verticalGradient(
                            colorStops = MaskCurve,
                            startY = maskStartPx,
                            endY = maskEndPx.coerceAtLeast(maskStartPx + 1f),
                        ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun DrawScope.drawBase(
    set: ArtworkBlurSet,
    cover: Boolean,
    artPx: Float,
    scrollPx: Float,
) {
    val floor = set.tint
    drawRect(floor)
    if (!cover) {
        drawCover(set.heavy, top = 0f, coverHeight = size.height, smearLength = 0f)
        return
    }
    translate(top = -scrollPx) {
        val smear = size.height * 1.2f
        drawCover(set.heavy, top = 0f, coverHeight = artPx, smearLength = smear)
        drawRect(
            brush =
                Brush.verticalGradient(
                    colors = listOf(floor.copy(alpha = 0f), floor.copy(alpha = 0.9f)),
                    startY = artPx,
                    endY = artPx + smear * 0.7f,
                ),
            topLeft = Offset(0f, artPx),
            size = Size(size.width, smear),
        )
    }
}

private fun DrawScope.drawScrim(
    set: ArtworkBlurSet,
    veil: Boolean = true,
) {
    val seam = set.tint
    if (veil) {
        drawRect(
            brush =
                Brush.verticalGradient(
                    0f to seam.copy(alpha = 0f),
                    VEIL_FROM to seam.copy(alpha = 0f),
                    1f to seam.copy(alpha = VEIL_STRENGTH),
                ),
        )
    }
    drawRect(
        brush =
            Brush.verticalGradient(
                SHADE_TOP to Color.Black.copy(alpha = 0f),
                SHADE_FULL to Color.Black.copy(alpha = SHADE_ALPHA),
                1f to Color.Black.copy(alpha = SHADE_ALPHA),
            ),
    )
    if (set.glare > 0.004f) {
        drawRect(
            brush =
                Brush.verticalGradient(
                    GLARE_TOP to Color.Black.copy(alpha = 0f),
                    GLARE_FULL to Color.Black.copy(alpha = GLARE_SHADE * set.glare),
                    1f to Color.Black.copy(alpha = GLARE_SHADE * set.glare),
                ),
        )
    }
}

private fun DrawScope.drawCover(
    image: ImageBitmap,
    top: Float,
    coverHeight: Float,
    smearLength: Float,
) {
    if (coverHeight < 1f) return
    val width = size.width
    val scale = maxOf(width / image.width, coverHeight / image.height)
    val srcWidth = (width / scale).roundToInt().coerceIn(1, image.width)
    val srcHeight = (coverHeight / scale).roundToInt().coerceIn(1, image.height)
    val srcX = ((image.width - srcWidth) / 2f).roundToInt().coerceIn(0, image.width - srcWidth)
    val srcY = ((image.height - srcHeight) / 2f).roundToInt().coerceIn(0, image.height - srcHeight)

    drawImage(
        image = image,
        srcOffset = IntOffset(srcX, srcY),
        srcSize = IntSize(srcWidth, srcHeight),
        dstOffset = IntOffset(0, top.roundToInt()),
        dstSize = IntSize(width.roundToInt(), coverHeight.roundToInt()),
        filterQuality = FilterQuality.Low,
    )
    if (smearLength >= 1f) {
        drawImage(
            image = image,
            srcOffset = IntOffset(srcX, srcY + srcHeight - 1),
            srcSize = IntSize(srcWidth, 1),
            dstOffset = IntOffset(0, (top + coverHeight).roundToInt()),
            dstSize = IntSize(width.roundToInt(), smearLength.roundToInt()),
            filterQuality = FilterQuality.Low,
        )
    }
}

private fun buildBlurSet(source: Bitmap): ArtworkBlurSet {
    val longest = maxOf(source.width, source.height)
    val soft = source.boxBlurred(BLUR_PASSES, longest / SOFT_DIVISOR)
    val medium = source.boxBlurred(BLUR_PASSES, longest / MEDIUM_DIVISOR)
    val heavy = source.boxBlurred(BLUR_PASSES, longest / HEAVY_DIVISOR)
    val (seam, glare) = seamAndGlare(heavy)
    return ArtworkBlurSet(
        soft = soft.asImageBitmap(),
        medium = medium.asImageBitmap(),
        heavy = heavy.asImageBitmap(),
        tint = seam,
        glare = glare,
    )
}

private fun seamAndGlare(bitmap: Bitmap): Pair<Color, Float> {
    val w = bitmap.width
    val h = bitmap.height
    val y0 = (h * 0.6f).toInt().coerceIn(0, h - 1)
    val rows = h - y0
    val pixels = IntArray(w * rows)
    bitmap.getPixels(pixels, 0, w, 0, y0, w, rows)
    val mid = w / 2
    val left = LongArray(3)
    val right = LongArray(3)
    var leftN = 0
    var rightN = 0
    var bright = 0
    for (row in 0 until rows) {
        for (x in 0 until w) {
            val p = pixels[row * w + x]
            val r = p shr 16 and 0xFF
            val g = p shr 8 and 0xFF
            val b = p and 0xFF
            val side = if (x < mid) left else right
            side[0] += r.toLong()
            side[1] += g.toLong()
            side[2] += b.toLong()
            if (x < mid) leftN++ else rightN++
            if (((54 * r + 183 * g + 19 * b) shr 8) >= GLARE_LUMA) bright++
        }
    }
    val a = seamTone(left, leftN)
    val b = seamTone(right, rightN)
    val averaged = Color((a.red + b.red) / 2f, (a.green + b.green) / 2f, (a.blue + b.blue) / 2f)
    val major = majorityColor(bitmap, fromY = 0.6f)
    val seam = if (major != null && major.share >= SEAM_MAJORITY_SHARE) seamTone(major.color) else averaged
    val share = bright.toFloat() / (pixels.size.coerceAtLeast(1))
    val glare = ((share - GLARE_FROM) / (GLARE_TO - GLARE_FROM)).coerceIn(0f, 1f)
    return seam to glare
}

private fun seamTone(sum: LongArray, count: Int): Color {
    val n = count.coerceAtLeast(1)
    return seamTone(Color((sum[0] / n).toInt(), (sum[1] / n).toInt(), (sum[2] / n).toInt()))
}

private fun seamTone(base: Color): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(base.toArgb(), hsl)
    val neutral = hsl[1] < SEAM_NEUTRAL_SATURATION
    hsl[1] = (hsl[1] * SEAM_SATURATION).coerceAtMost(SEAM_MAX_SATURATION)
    val minLight = if (neutral) SEAM_NEUTRAL_MIN_LIGHT else SEAM_MIN_LIGHT
    val maxLight = if (neutral) SEAM_NEUTRAL_MAX_LIGHT else SEAM_MAX_LIGHT
    hsl[2] = hsl[2].coerceIn(minLight, maxLight)
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun easeStep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * x * (x * (x * 6f - 15f) + 10f)
}

private const val MASK_STOPS = 16

private val MaskCurve =
    Array(MASK_STOPS + 1) { i ->
        val t = i / MASK_STOPS.toFloat()
        t to Color.Black.copy(alpha = 1f - easeStep(t))
    }

private val NoScroll: () -> Float = { 0f }

private val BackdropFloor = Color(0xFF121212)

private val blurSetCache =
    object : LinkedHashMap<String, ArtworkBlurSet>(0, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArtworkBlurSet>?) = size > 6
    }

private const val VEIL_FROM = 0.552f
private const val VEIL_STRENGTH = 0.7f
private const val SHADE_TOP = 0.538f
private const val SHADE_FULL = 0.75f
private const val SHADE_ALPHA = 0.24f
private const val GLARE_TOP = 0.48f
private const val GLARE_FULL = 0.545f
private const val GLARE_SHADE = 0.3f

private const val GLARE_LUMA = 194
private const val GLARE_FROM = 0.35f
private const val GLARE_TO = 0.75f

private const val SEAM_MIN_LIGHT = 0.10f
private const val SEAM_MAX_LIGHT = 0.50f
private const val SEAM_SATURATION = 1.05f
private const val SEAM_MAX_SATURATION = 0.62f
private const val SEAM_NEUTRAL_SATURATION = 0.14f
private const val SEAM_NEUTRAL_MAX_LIGHT = 0.90f
private const val SEAM_NEUTRAL_MIN_LIGHT = 0.03f
private const val SEAM_MAJORITY_SHARE = 0.22f

private const val BLUR_SOURCE_PX = 160
private const val BLUR_PASSES = 3

private const val SOFT_DIVISOR = 40
private const val MEDIUM_DIVISOR = 16
private const val HEAVY_DIVISOR = 6

private const val BLUR_ATTEMPTS = 3
private const val BLUR_RETRY_DELAY_MS = 1_500L
private const val BACKDROP_FADE_MS = 700
