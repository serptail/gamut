package com.gamut.core.designsystem

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gamut.core.model.VideoStill

private const val VIDEO_HEIGHT = 0.86f

private val VideoCorner = 9.dp

fun Modifier.trackArtSize(
    url: String?,
    side: Dp,
): Modifier = if (VideoStill.matches(url)) size(side * VIDEO_HEIGHT * VideoStill.ASPECT, side * VIDEO_HEIGHT) else size(side)

fun trackArtShape(
    url: String?,
    cover: Shape,
): Shape = if (VideoStill.matches(url)) RoundedCornerShape(VideoCorner) else cover

fun LazyItemScope.gliding(): Modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = GamutMotion.itemPlacement, fadeOutSpec = null)

fun artCandidates(url: String?): List<String> {
    val address = url?.takeIf { it.isNotBlank() } ?: return emptyList()
    if (!VideoStill.matches(address)) return listOf(address)
    val small = address.endsWith("/mqdefault.jpg")
    return VideoStill.candidates(address, if (small) 1 else VideoStill.HD)
}
