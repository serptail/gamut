package com.gamut.feature.search

import com.gamut.core.designsystem.elasticRow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.gamut.core.designsystem.squareArtUrl
import com.gamut.core.model.Track
import com.gamut.core.model.VideoStill
import com.gamut.core.model.isVideo

internal const val RECENT_SHOWN = 12

private val RecentHeight = 120.dp

@Composable
internal fun RecentlyPlayedRow(
    tracks: List<Track>,
    onPlay: (Track, List<Track>) -> Unit,
) {
    val shown = tracks.take(RECENT_SHOWN)
    val heading = MaterialTheme.colorScheme.onBackground
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp)) {
        Text(
            "Recently played",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
            color = heading,
            modifier = Modifier.padding(start = DiscoverInset, end = DiscoverInset, bottom = 12.dp),
        )
        LazyRow(
            modifier = Modifier.elasticRow(),
            contentPadding = PaddingValues(horizontal = DiscoverInset),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(shown, key = { it.isrc }) { track ->
                val aspect = if (track.isVideo) VideoStill.ASPECT else 1f
                Column(Modifier.width(RecentHeight * aspect).clickable { onPlay(track, shown) }) {
                    AsyncImage(
                        model = remember(track.albumArtUrl) { squareArtUrl(track.albumArtUrl, 320) },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(aspect)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                    )
                    Text(
                        track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = heading,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(
                        track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = heading.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
