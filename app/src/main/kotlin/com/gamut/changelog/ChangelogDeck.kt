package com.gamut.changelog

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.gamut.core.designsystem.ink
import kotlin.math.abs

private val CardShape = RoundedCornerShape(14.dp)
private val MaxCardWidth = 150.dp
private val CardElevation = 8.dp
private val ArcDrop = 5.dp
private val Slack = 10.dp

private const val OVERLAP = 0.1f
private const val TILT_DEGREES = 4.5f
private const val DEFAULT_ASPECT = 0.45f

@Composable
internal fun ShotDeck(
    shots: List<Int>,
    modifier: Modifier = Modifier,
) {
    if (shots.isEmpty()) return
    val size = painterResource(shots.first()).intrinsicSize
    val aspect = if (size.height > 0f) size.width / size.height else DEFAULT_ASPECT
    val count = shots.size
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val cardWidth = minOf(MaxCardWidth, maxWidth / (count - (count - 1) * OVERLAP))
        val cardHeight = cardWidth / aspect
        val step = cardWidth * (1f - OVERLAP)
        val start = (maxWidth - (cardWidth + step * (count - 1))) / 2
        val mid = (count - 1) / 2f
        Box(Modifier.fillMaxWidth().height(cardHeight + ArcDrop * (mid * mid) + Slack)) {
            shots.forEachIndexed { index, res ->
                val fromMid = index - mid
                Image(
                    painter = painterResource(res),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .offset(x = start + step * index, y = ArcDrop * (fromMid * fromMid))
                            .size(cardWidth, cardHeight)
                            .zIndex(count - abs(fromMid))
                            .graphicsLayer {
                                rotationZ = fromMid * TILT_DEGREES
                                shadowElevation = CardElevation.toPx()
                                shape = CardShape
                                clip = true
                            }.border(1.dp, ink(0.14f), CardShape),
                )
            }
        }
    }
}
