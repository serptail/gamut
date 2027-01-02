package com.gamut.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.gamut.core.designsystem.ArtPlaceholder
import com.gamut.core.designsystem.NowPlayingBars
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.artTileColor
import com.gamut.core.designsystem.elasticRow
import com.gamut.core.designsystem.pressScale
import com.gamut.core.designsystem.thumbnailBorder
import com.gamut.core.model.VideoStill

internal const val VIDEO_ASPECT = VideoStill.ASPECT

private val RowStillWidth = 96.dp

internal data class VideoFace(
    val videoId: String,
    val title: String,
    val artist: String,
    val detail: String = "",
    val badge: String? = null,
    val length: String = "",
)

internal fun VideoEntry.face() =
    VideoFace(
        videoId = videoId,
        title = title,
        artist = artist,
        detail = if (views > 0) "${formatCount(views)} views" else "",
        badge = kind.label?.takeIf { kind != VideoKind.OFFICIAL },
        length = formatDuration(durationMs),
    )

internal fun Suggestion.Video.face() = VideoFace(videoId, title, artist, detail = plays.orEmpty())

@Composable
internal fun VideoPicture(
    videoId: String,
    modifier: Modifier = Modifier,
    large: Boolean = true,
) {
    val context = LocalContext.current
    val urls = remember(videoId, large) { VideoStill.candidates("https://i.ytimg.com/vi/$videoId/", if (large) VideoStill.HD else 1) }
    var attempt by remember(urls) { mutableIntStateOf(0) }
    Box(modifier.background(artTileColor()), contentAlignment = Alignment.Center) {
        val url = urls.getOrNull(attempt)
        if (url == null) {
            ArtPlaceholder()
        } else {
            AsyncImage(
                model = remember(url) { ImageRequest.Builder(context).data(url).crossfade(180).build() },
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onError = { attempt++ },
            )
        }
    }
}

@Composable
private fun VideoCover(
    face: VideoFace,
    playing: Boolean,
    corner: Dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(corner)
    Box(modifier.aspectRatio(VIDEO_ASPECT).clip(shape).thumbnailBorder(shape)) {
        VideoPicture(face.videoId, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to Color.Transparent, 0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.5f)),
            ),
        )
        if (face.badge != null) {
            CoverTag(face.badge, Modifier.align(Alignment.TopStart).padding(8.dp))
        }
        if (playing) {
            Box(
                Modifier.align(Alignment.Center).size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) { NowPlayingBars(color = Color.White) }
        } else {
            Row(Modifier.align(Alignment.BottomStart).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(TablerIcons.Play, null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        if (face.length.isNotEmpty()) {
            CoverTag(face.length, Modifier.align(Alignment.BottomEnd).padding(8.dp))
        }
    }
}

@Composable
private fun CoverTag(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold),
        maxLines = 1,
        modifier =
            modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun VideoCaption(
    face: VideoFace,
    titleSize: Int,
    titleLines: Int,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            face.title,
            style =
                MaterialTheme.typography.bodyMedium.copy(
                    fontSize = titleSize.sp,
                    lineHeight = (titleSize + 5).sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            color = TextPrimary,
            maxLines = titleLines,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOf(face.artist, face.detail).filter { it.isNotBlank() }.joinToString(" \u00B7 "),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun VideoFace.spoken() = listOf("Video", title, artist, detail).filter { it.isNotBlank() }.joinToString(", ")

@Composable
internal fun VideoCard(
    face: VideoFace,
    width: Dp,
    playing: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Column(
        Modifier
            .width(width)
            .pressScale(onClick = onClick, onLongClick = onLongClick, scaleDown = 0.96f)
            .semantics(mergeDescendants = true) { contentDescription = face.spoken() },
    ) {
        VideoCover(face, playing, corner = 14.dp, modifier = Modifier.fillMaxWidth())
        VideoCaption(face, titleSize = 14, titleLines = 1, modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp))
    }
}

@Composable
internal fun VideoFeedCard(
    face: VideoFace,
    playing: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .pressScale(onClick = onClick, onLongClick = onMore, scaleDown = 0.98f)
            .semantics { contentDescription = face.spoken() },
    ) {
        VideoCover(face, playing, corner = 18.dp, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Top) {
            VideoCaption(face, titleSize = 16, titleLines = 2, modifier = Modifier.weight(1f).padding(start = 2.dp, end = 8.dp))
            RowIconButton(TablerIcons.MoreVertical, "More options", TextSecondary, onMore)
        }
    }
}

@Composable
internal fun SmallVideoStill(
    videoId: String,
    width: Dp,
) {
    val shape = RoundedCornerShape(9.dp)
    VideoPicture(videoId, Modifier.width(width).aspectRatio(VIDEO_ASPECT).clip(shape).thumbnailBorder(shape), large = false)
}

@Composable
internal fun VideoRow(
    face: VideoFace,
    playing: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InteractiveSurface(
        shape = RowShape,
        pressedScale = 0.98f,
        onClick = onClick,
        onLongClick = onMore,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = face.spoken() },
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    ) { _ ->
        Box(contentAlignment = Alignment.Center) {
            SmallVideoStill(face.videoId, RowStillWidth)
            if (playing) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) { NowPlayingBars(color = Color.White) }
            }
        }
        VideoCaption(face, titleSize = 15, titleLines = 1, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        if (face.length.isNotEmpty()) {
            Text(face.length, style = MaterialTheme.typography.labelMedium, color = TextTertiary, maxLines = 1)
        }
        RowIconButton(TablerIcons.MoreVertical, "More options", TextSecondary, onMore)
    }
}

@Composable
internal fun VideoShelf(
    faces: List<VideoFace>,
    cardWidth: Dp,
    nowPlayingIsrc: String?,
    onOpen: (Int) -> Unit,
    onMore: ((Int) -> Unit)? = null,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().elasticRow(),
        contentPadding = PaddingValues(horizontal = DiscoverInset),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(faces.size, key = { faces[it].videoId }) { i ->
            VideoCard(
                face = faces[i],
                width = cardWidth,
                playing = nowPlayingIsrc == "youtube:${faces[i].videoId}",
                onClick = { onOpen(i) },
                onLongClick = onMore?.let { more -> { more(i) } },
            )
        }
    }
}
