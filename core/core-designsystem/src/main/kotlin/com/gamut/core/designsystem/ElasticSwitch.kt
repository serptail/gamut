package com.gamut.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun ElasticSwitch(
    checked: Boolean,
    trackOn: Color,
    trackOff: Color,
    thumbOn: Color,
    thumbOff: Color,
    modifier: Modifier = Modifier,
    width: Dp = 50.dp,
    height: Dp = 29.dp,
    inset: Dp = 3.dp,
) {
    val position by animateFloatAsState(if (checked) 1f else 0f, GamutMotion.snap, label = "elastic-switch")
    Canvas(modifier.size(width, height)) {
        val p = position.coerceIn(0f, 1f)
        drawRoundRect(lerp(trackOff, trackOn, p), cornerRadius = CornerRadius(size.height / 2f))
        val pad = inset.toPx()
        val thumb = size.height - pad * 2f
        val travel = size.width - pad * 2f - thumb
        val left = MotionMath.spanStart(p, THUMB_ELASTICITY) * travel
        val right = (MotionMath.spanEnd(p, THUMB_ELASTICITY) - 1f) * travel + thumb
        val thin = (right - left - thumb) * THUMB_THINNING
        drawRoundRect(
            color = lerp(thumbOff, thumbOn, p),
            topLeft = Offset(pad + left, pad + thin / 2f),
            size = Size(right - left, thumb - thin),
            cornerRadius = CornerRadius((thumb - thin) / 2f),
        )
    }
}

private const val THUMB_ELASTICITY = 0.9f
private const val THUMB_THINNING = 0.22f
