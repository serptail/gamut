package com.gamut.feature.playerui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SLOTS = 6
private const val MAX_COLOR_COUNT = 32
private const val BITMAP_AREA = 8000
private const val IMAGE_SIZE = 200

private const val MOTION_CROP_START = 0.70f

private val glowCache =
    object : LinkedHashMap<String, List<Color>>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Color>>?): Boolean = size > 24
    }

@Composable
internal fun rememberImmersiveGlowSource(
    url: String?,
    motionActive: Boolean,
    fallback: Color,
): State<List<Color>?> {
    val context = LocalContext.current
    val key = url?.let { "$it|$motionActive" }
    return produceState<List<Color>?>(initialValue = key?.let { synchronized(glowCache) { glowCache[it] } }, key, fallback) {
        if (url.isNullOrBlank() || key == null) {
            value = null
            return@produceState
        }
        val cached = synchronized(glowCache) { glowCache[key] }
        if (cached != null) {
            value = cached
            return@produceState
        }
        val colors = loadGlowColors(context, url, motionActive, fallback.toArgb())
        if (colors != null) {
            synchronized(glowCache) { glowCache[key] = colors }
            value = colors
        }
    }
}

private suspend fun loadGlowColors(
    context: Context,
    url: String,
    motionActive: Boolean,
    fallbackColor: Int,
): List<Color>? =
    try {
        val request =
            ImageRequest
                .Builder(context)
                .data(url)
                .memoryCacheKey(url)
                .diskCacheKey(url)
                .diskCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(CachePolicy.ENABLED)
                .size(IMAGE_SIZE, IMAGE_SIZE)
                .allowHardware(false)
                .build()
        val result = withContext(Dispatchers.IO) { context.imageLoader.execute(request) } as? SuccessResult
        val bitmap = (result?.drawable as? BitmapDrawable)?.bitmap
        if (bitmap == null) {
            null
        } else {
            withContext(Dispatchers.Default) {
                val source =
                    if (motionActive && bitmap.height > 4) {
                        val startY = (bitmap.height * MOTION_CROP_START).toInt().coerceAtLeast(0)
                        Bitmap.createBitmap(bitmap, 0, startY, bitmap.width, (bitmap.height - startY).coerceAtLeast(1))
                    } else {
                        bitmap
                    }
                val palette =
                    Palette
                        .from(source)
                        .maximumColorCount(MAX_COLOR_COUNT)
                        .resizeBitmapArea(BITMAP_AREA)
                        .generate()
                ImmersiveColorExtractor.extractGradientColors(palette, fallbackColor).padded(SLOTS)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

private fun List<Color>.padded(size: Int): List<Color> = if (isEmpty()) this else List(size) { this[it % this.size] }

internal object ImmersiveColorExtractor {
    fun extractGradientColors(
        palette: Palette,
        fallbackColor: Int,
    ): List<Color> {
        val allSwatches =
            listOfNotNull(
                palette.vibrantSwatch,
                palette.lightVibrantSwatch,
                palette.darkVibrantSwatch,
                palette.dominantSwatch,
                palette.mutedSwatch,
                palette.darkMutedSwatch,
                palette.lightMutedSwatch,
            ).distinctBy { it.rgb }

        val rankedSwatches = allSwatches.sortedByDescending { colorWeight(it) }
        val availableColors = mutableListOf<Color>()

        fun addIfUnique(
            color: Color,
            saturationFactor: Float,
        ) {
            if (!isSimilarToAny(color, availableColors)) {
                availableColors.add(enhanceColorVividness(color, saturationFactor))
            }
        }

        for (swatch in rankedSwatches) {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(swatch.rgb, hsv)
            val satFactor = if (hsv[1] > 0.3f) 1.25f else 1.05f
            addIfUnique(Color(swatch.rgb), satFactor)
            if (availableColors.size >= SLOTS) break
        }

        val totalPopulation = allSwatches.sumOf { it.population }.coerceAtLeast(1)
        val weightedSaturation =
            allSwatches
                .sumOf { swatch ->
                    val hsv = FloatArray(3)
                    android.graphics.Color.colorToHSV(swatch.rgb, hsv)
                    (hsv[1] * swatch.population).toDouble()
                }.toFloat() / totalPopulation.toFloat()

        val dominantColor = availableColors.firstOrNull() ?: Color(fallbackColor)
        val isGreyscaleImage = weightedSaturation < 0.22f || isNearGray(dominantColor)

        if (isGreyscaleImage) {
            availableColors.clear()
            val baseBrightness =
                allSwatches.maxByOrNull { it.population }?.let { swatch ->
                    val hsv = FloatArray(3)
                    android.graphics.Color.colorToHSV(swatch.rgb, hsv)
                    hsv[2]
                } ?: 0.10f
            val greyStops =
                floatArrayOf(
                    (baseBrightness * 1.2f).coerceIn(0.06f, 0.40f),
                    (baseBrightness * 0.9f).coerceIn(0.04f, 0.28f),
                    (baseBrightness * 0.6f).coerceIn(0.02f, 0.16f),
                    (baseBrightness * 1.4f).coerceIn(0.08f, 0.44f),
                    (baseBrightness * 0.7f).coerceIn(0.03f, 0.20f),
                    (baseBrightness * 0.5f).coerceIn(0.01f, 0.12f),
                )
            while (availableColors.size < SLOTS) {
                val v = greyStops[availableColors.size % greyStops.size]
                availableColors.add(Color(android.graphics.Color.HSVToColor(floatArrayOf(0f, 0f, v))))
            }
            return availableColors
        }

        val fallbackSeed =
            Color(fallbackColor).takeUnless { isNearGray(it) }
                ?: palette.dominantSwatch?.let { Color(it.rgb) }?.takeUnless { isNearGray(it) }
                ?: Color.DarkGray

        val seed = availableColors.firstOrNull() ?: fallbackSeed
        val targets = listOf(25f, -25f, 55f, -55f, 120f, -120f, 180f, 150f, -150f)
        val valueTargets = floatArrayOf(0.82f, 0.74f, 0.68f, 0.6f, 0.86f, 0.7f)

        val baseCandidates = (availableColors.toList() + seed).distinct()
        var baseIndex = 0
        var targetIndex = 0
        while (availableColors.size < SLOTS) {
            val baseColor = baseCandidates[baseIndex % baseCandidates.size]
            val hueShiftDegrees = targets[targetIndex % targets.size]
            val valueTarget = valueTargets[availableColors.size % valueTargets.size]
            val derived =
                tuneColorForMesh(
                    hueShift(baseColor, hueShiftDegrees),
                    saturationMin = 0.62f,
                    saturationBoost = 1.08f,
                    valueTarget = valueTarget,
                    valueMin = 0.38f,
                    valueMax = 0.9f,
                )
            if (!isSimilarToAny(derived, availableColors)) {
                availableColors.add(derived)
            }
            baseIndex++
            targetIndex++
            if (baseIndex > 40) break
        }

        if (availableColors.isEmpty()) {
            availableColors.add(tuneColorForMesh(fallbackSeed, 0.62f, 1.08f, 0.75f, 0.38f, 0.9f))
        }
        return availableColors
    }

    private fun enhanceColorVividness(
        color: Color,
        saturationFactor: Float,
    ): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        hsv[1] = (hsv[1] * saturationFactor).coerceAtMost(1.0f)
        hsv[2] = (hsv[2] * 1.02f).coerceIn(0.32f, 0.88f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    private fun colorWeight(swatch: Palette.Swatch): Float {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(swatch.rgb, hsv)
        val vibrancyBonus = if (hsv[1] > 0.3f && hsv[2] in 0.2f..0.9f) 1.3f else 1.0f
        return swatch.population.toFloat() * vibrancyBonus
    }

    private fun isSimilarColor(
        a: Color,
        b: Color,
    ): Boolean {
        val hsvA = FloatArray(3)
        val hsvB = FloatArray(3)
        android.graphics.Color.colorToHSV(a.toArgb(), hsvA)
        android.graphics.Color.colorToHSV(b.toArgb(), hsvB)

        val hueDiffRaw = kotlin.math.abs(hsvA[0] - hsvB[0])
        val hueDiff = kotlin.math.min(hueDiffRaw, 360f - hueDiffRaw)
        if (hueDiff < 12f && kotlin.math.abs(hsvA[1] - hsvB[1]) < 0.12f && kotlin.math.abs(hsvA[2] - hsvB[2]) < 0.12f) return true

        val threshold = 28
        return kotlin.math.abs((a.red * 255).toInt() - (b.red * 255).toInt()) < threshold &&
            kotlin.math.abs((a.green * 255).toInt() - (b.green * 255).toInt()) < threshold &&
            kotlin.math.abs((a.blue * 255).toInt() - (b.blue * 255).toInt()) < threshold
    }

    private fun isSimilarToAny(
        color: Color,
        colors: List<Color>,
    ): Boolean = colors.any { isSimilarColor(color, it) }

    private fun hueShift(
        color: Color,
        degrees: Float,
    ): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        hsv[0] = ((hsv[0] + degrees) % 360f + 360f) % 360f
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    private fun tuneColorForMesh(
        color: Color,
        saturationMin: Float,
        saturationBoost: Float,
        valueTarget: Float,
        valueMin: Float,
        valueMax: Float,
    ): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        hsv[1] = (kotlin.math.max(hsv[1], saturationMin) * saturationBoost).coerceIn(0f, 1f)
        hsv[2] = (hsv[2] * 0.85f + valueTarget * 0.15f).coerceIn(valueMin, valueMax)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    private fun isNearGray(color: Color): Boolean {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        return hsv[1] < 0.15f || hsv[2] < 0.08f
    }
}
