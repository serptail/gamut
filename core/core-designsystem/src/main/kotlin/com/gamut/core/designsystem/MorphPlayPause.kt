package com.gamut.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.util.lerp

private const val GRID = 24f
private const val ROUNDING = 1.3f
private const val SQUEEZE = 0.12f
private const val SECOND_HALF_LAG = 0.16f

private val PlayNear = floatArrayOf(7.6f, 5.9f, 13f, 9.12f, 13f, 14.88f, 7.6f, 18.1f)
private val PlayFar = floatArrayOf(13f, 9.12f, 17.9f, 12f, 17.9f, 12f, 13f, 14.88f)
private val PauseNear = floatArrayOf(6.9f, 5.9f, 9.3f, 5.9f, 9.3f, 18.1f, 6.9f, 18.1f)
private val PauseFar = floatArrayOf(14.7f, 5.9f, 17.1f, 5.9f, 17.1f, 18.1f, 14.7f, 18.1f)

@Composable
fun MorphPlayPause(
    playing: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    description: String? = if (playing) "Pause" else "Play",
) {
    val progress by animateFloatAsState(if (playing) 1f else 0f, GamutMotion.morph, label = "morph-play-pause")
    val path = remember { Path() }
    val solid = tint.copy(alpha = 1f)
    Canvas(
        modifier
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .graphicsLayer {
                alpha = tint.alpha
                if (tint.alpha < 1f) compositingStrategy = CompositingStrategy.Offscreen
            },
    ) {
        val p = progress
        val far = (p - SECOND_HALF_LAG * p * (1f - p) * 4f)
        path.rewind()
        path.addHalf(PlayNear, PauseNear, p)
        path.addHalf(PlayFar, PauseFar, far)
        val inFlight = (4f * p * (1f - p)).coerceIn(0f, 1f)
        scale(1f - SQUEEZE * inFlight) {
            scale(size.minDimension / GRID, pivot = Offset.Zero) {
                drawPath(path, solid)
                drawPath(path, solid, style = Stroke(ROUNDING * 2f, join = StrokeJoin.Round))
            }
        }
    }
}

private fun Path.addHalf(
    from: FloatArray,
    to: FloatArray,
    t: Float,
) {
    for (i in from.indices step 2) {
        val x = lerp(from[i], to[i], t)
        val y = lerp(from[i + 1], to[i + 1], t)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
