package com.gamut.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun NowPlayingBars(
    color: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "now-playing")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = TAU,
        animationSpec = infiniteRepeatable(tween(LOOP_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }

    Canvas(modifier.size(width = 16.dp, height = 14.dp)) {
        val barW = 2.5.dp.toPx()
        val gap = 2.dp.toPx()
        val maxH = size.height
        val minH = barW
        val radius = CornerRadius(barW / 2f)
        val p = phase.value
        val g = grow.value
        BARS.forEachIndexed { i, bar ->
            val wave = WEIGHT_A * sin(bar.fa * p + bar.pa) + (1f - WEIGHT_A) * sin(bar.fb * p + bar.pb)
            val n = (wave + 1f) / 2f
            val eased = n * n * (3f - 2f * n)
            val h = minH + (maxH - minH) * eased * g
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (barW + gap), (maxH - h) / 2f),
                size = Size(barW, h),
                cornerRadius = radius,
            )
        }
    }
}

private const val LOOP_MS = 6000
private const val WEIGHT_A = 0.62f
private val TAU = (2 * PI).toFloat()

private class Bar(val fa: Int, val pa: Float, val fb: Int, val pb: Float)

private val BARS =
    arrayOf(
        Bar(6, 0.0f, 11, 1.3f),
        Bar(8, 2.1f, 13, 0.4f),
        Bar(7, 4.0f, 10, 2.7f),
        Bar(9, 5.2f, 14, 5.9f),
    )
