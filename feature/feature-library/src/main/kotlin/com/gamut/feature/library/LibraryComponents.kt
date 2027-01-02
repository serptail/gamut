package com.gamut.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.MusicNote
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.artCandidates
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.thumbnailBorder
import com.gamut.core.designsystem.trackArtShape
import com.gamut.core.designsystem.trackArtSize
import com.gamut.core.model.Track

internal val RowArtShape = RoundedCornerShape(14.dp)

@Composable
internal fun CoverImage(
    url: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val candidates = remember(url) { artCandidates(url) }
    var attempt by remember(url) { mutableIntStateOf(0) }
    val request =
        remember(url, attempt) {
            ImageRequest
                .Builder(context)
                .data(candidates.getOrNull(attempt))
                .crossfade(false)
                .build()
        }
    var failed by remember(url) { mutableStateOf(false) }
    val noArt = url.isBlank()
    val flat = flatCoverFill()
    Box(modifier.background(flat), contentAlignment = Alignment.Center) {
        if (!noArt) {
            AsyncImage(
                model = request,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onError = { if (attempt < candidates.lastIndex) attempt++ else failed = true },
            )
        }
        if (noArt || failed) {
            Icon(PhosphorIcons.Bold.MusicNote, null, tint = ink(0.45f), modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
internal fun TrackCover(
    track: Track,
    side: Dp,
    shape: Shape = RowArtShape,
) {
    val art = track.albumArtUrl
    val url = remember(art) { resolveCoverUrl(art, 200) }
    CoverImage(url, Modifier.trackArtSize(art, side).softCover(trackArtShape(art, shape)))
}

@Composable
internal fun flatCoverFill(): Color = ink(0.08f).compositeOver(LocalCoverPalette.current.base)

internal fun Modifier.softCover(
    shape: androidx.compose.ui.graphics.Shape = RowArtShape,
    elevation: androidx.compose.ui.unit.Dp = 0.dp,
): Modifier =
    this
        .then(
            if (elevation > 0.dp) {
                Modifier.shadow(elevation, shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
            } else {
                Modifier
            },
        ).clip(shape)
        .thumbnailBorder(shape)
