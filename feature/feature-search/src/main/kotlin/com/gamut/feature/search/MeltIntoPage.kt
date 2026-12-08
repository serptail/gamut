package com.gamut.feature.search

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

internal fun Modifier.meltIntoPage(from: Float = 0.45f): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val span = 1f - from
        drawRect(
            brush =
                Brush.verticalGradient(
                    from to Color.Black,
                    from + span * 0.30f to Color.Black.copy(alpha = 0.78f),
                    from + span * 0.60f to Color.Black.copy(alpha = 0.38f),
                    from + span * 0.85f to Color.Black.copy(alpha = 0.10f),
                    1f to Color.Transparent,
                ),
            blendMode = BlendMode.DstIn,
        )
    }
