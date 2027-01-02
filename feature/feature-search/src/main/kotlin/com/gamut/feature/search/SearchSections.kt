package com.gamut.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamut.core.designsystem.ArtImage
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.elasticRow
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.pressScale
import com.gamut.core.designsystem.thumbArtUrl
import com.gamut.core.designsystem.thumbnailBorder
import com.gamut.core.model.Track

internal val ResultScopes =
    listOf(SearchScope.TOP, SearchScope.SONGS, SearchScope.VIDEOS, SearchScope.ARTISTS, SearchScope.ALBUMS, SearchScope.PLAYLISTS)

internal fun tabsFor(intent: QueryIntent): List<SearchScope> =
    when (intent.scope) {
        SearchScope.LYRICS -> ResultScopes + SearchScope.LYRICS
        SearchScope.VIBES -> ResultScopes + SearchScope.VIBES
        else -> ResultScopes
    }

private const val TOP_SONG_PREVIEW = 5
private const val CAROUSEL_PREVIEW = 10
private val ShelfVideoWidth = 264.dp

private const val LARGE_VIDEOS = 3

@Composable
internal fun SearchScopeRow(
    tabs: List<SearchScope>,
    selected: SearchScope,
    onSelect: (SearchScope) -> Unit,
) {
    LazyRow(
        Modifier.fillMaxWidth().elasticRow(),
        contentPadding = PaddingValues(horizontal = DiscoverInset, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(tabs, key = { it.name }) { tab -> Pill(tab.label, tab == selected) { onSelect(tab) } }
    }
}

private val TagOperators =
    listOf("Artist" to "artist:", "Song" to "title:", "Video" to "video:", "Album" to "album:", "Lyrics" to "lyrics:", "Playlist" to "playlist:")

@Composable
internal fun SearchTagRow(
    query: String,
    onQuery: (String) -> Unit,
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth()) {
        LazyRow(
            Modifier.fillMaxWidth().elasticRow(),
            contentPadding = PaddingValues(horizontal = DiscoverInset, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(TagOperators, key = { it.second }) { (label, op) ->
                Pill(label, query.trimStart().lowercase().startsWith(op)) { onQuery(QueryParser.withOperator(query, op)) }
            }
            item(key = "tag-vibe") { Pill("Vibe", open == "vibe") { open = if (open == "vibe") null else "vibe" } }
            item(key = "tag-genre") { Pill("Type", open == "genre") { open = if (open == "genre") null else "genre" } }
        }
        val chips =
            when (open) {
                "vibe" -> Vocabulary.vibes.map { "#${it.id}" to it.label }
                "genre" -> Vocabulary.genres.map { "#${it.id}" to it.label }
                else -> emptyList()
            }
        if (chips.isNotEmpty()) {
            LazyRow(
                Modifier.fillMaxWidth().elasticRow(),
                contentPadding = PaddingValues(horizontal = DiscoverInset, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(chips, key = { it.first }) { (tag, label) -> Pill(label, false) { onPick(tag) } }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    onSeeAll: (() -> Unit)?,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = DiscoverInset, end = DiscoverInset, top = 16.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
            color = TextPrimary,
            modifier = Modifier.weight(1f),
        )
        if (onSeeAll != null) {
            Text(
                "See all",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = TextSecondary,
                modifier = Modifier.pressScale(onClick = onSeeAll, scaleDown = 0.94f).padding(vertical = 4.dp, horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun EntryImage(
    url: String?,
    shape: Shape,
    size: androidx.compose.ui.unit.Dp,
    description: String,
) {
    ArtImage(
        url = remember(url) { thumbArtUrl(url, 320) },
        modifier = Modifier.size(size).clip(shape).thumbnailBorder(shape),
        contentDescription = description,
        fallback = { ArtworkFallbackIcon() },
    )
}

@Composable
private fun EntryRow(
    title: String,
    subtitle: String,
    imageUrl: String?,
    circle: Boolean,
    verified: Boolean,
    onClick: () -> Unit,
) {
    val shape = if (circle) CircleShape else RoundedCornerShape(8.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(68.dp)
            .pressScale(onClick = onClick, scaleDown = 0.985f)
            .padding(horizontal = DiscoverInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EntryImage(imageUrl, shape, 52.dp, title)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (verified) VerifiedBadge(Modifier.padding(start = 5.dp), size = 15.dp)
            }
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CarouselCard(
    title: String,
    subtitle: String,
    imageUrl: String?,
    circle: Boolean,
    onClick: () -> Unit,
) {
    val shape = if (circle) CircleShape else RoundedCornerShape(12.dp)
    Column(
        Modifier.width(132.dp).pressScale(onClick = onClick, scaleDown = 0.96f),
        horizontalAlignment = if (circle) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        EntryImage(imageUrl, shape, 132.dp, title)
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(subtitle, style = MaterialTheme.typography.labelMedium, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun artistSubtitle(a: ArtistEntry) = if (a.fans > 0) "Artist \u00B7 ${formatCount(a.fans)} fans" else "Artist"

private fun albumSubtitle(a: AlbumEntry): String {
    val kind = a.kind?.replaceFirstChar { it.uppercase() } ?: "Album"
    return listOfNotNull(kind, a.artist.takeIf { it.isNotBlank() }, a.year).joinToString(" \u00B7 ")
}

private fun playlistSubtitle(p: PlaylistEntry) = if (p.trackCount > 0) "Playlist \u00B7 ${p.trackCount} songs" else "Playlist"

private class TopFace(
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val circle: Boolean,
    val verified: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun TopResultCard(
    top: TopResult,
    onArtist: (ArtistEntry) -> Unit,
    onSong: (Track) -> Unit,
    onAlbum: (AlbumEntry) -> Unit,
    onPlaylist: (PlaylistEntry) -> Unit,
    onVideo: (VideoEntry) -> Unit,
    onVideoMore: (VideoEntry) -> Unit,
    nowPlayingIsrc: String?,
) {
    if (top is TopResult.OfVideo) {
        VideoFeedCard(
            face = top.hit.face(),
            playing = nowPlayingIsrc == top.hit.track.isrc,
            onClick = { onVideo(top.hit) },
            onMore = { onVideoMore(top.hit) },
            modifier = Modifier.padding(horizontal = DiscoverInset).padding(top = 4.dp, bottom = 8.dp),
        )
        return
    }
    val face =
        when (top) {
            is TopResult.OfArtist ->
                TopFace(top.hit.name, "Artist", top.hit.imageUrl, true, isVerifiedArtist(top.hit.fans)) { onArtist(top.hit) }

            is TopResult.OfSong ->
                TopFace(top.track.title, "Song \u00B7 ${top.track.artist}", top.track.albumArtUrl, false, false) { onSong(top.track) }

            is TopResult.OfAlbum -> TopFace(top.hit.title, albumSubtitle(top.hit), top.hit.imageUrl, false, false) { onAlbum(top.hit) }

            is TopResult.OfPlaylist -> TopFace(top.hit.title, playlistSubtitle(top.hit), top.hit.imageUrl, false, false) { onPlaylist(top.hit) }

            is TopResult.OfVideo -> return
        }
    InteractiveSurface(
        shape = CardShapeLarge,
        pressedScale = 0.97f,
        onClick = face.onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp).padding(bottom = 6.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
    ) { _ ->
        EntryImage(face.imageUrl, if (face.circle) CircleShape else RoundedCornerShape(10.dp), 72.dp, face.title)
        Column(Modifier.weight(1f).padding(start = 18.dp, end = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    face.title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 20.sp, lineHeight = 24.sp),
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (face.verified) VerifiedBadge(Modifier.padding(start = 8.dp), size = 22.dp)
            }
            Text(face.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(TablerIcons.ArrowRight, null, tint = ink(0.5f), modifier = Modifier.size(22.dp))
    }
}

internal fun LazyListScope.overviewItems(
    overview: SearchOverview,
    pages: SectionPages,
    scope: SearchScope,
    songs: List<Track>,
    wide: Boolean,
    resultCell: @Composable (Track) -> Unit,
    onScope: (SearchScope) -> Unit,
    onArtist: (ArtistEntry) -> Unit,
    onAlbum: (AlbumEntry) -> Unit,
    onPlaylist: (PlaylistEntry) -> Unit,
    onSong: (Track) -> Unit,
    onVideo: (VideoEntry, List<VideoEntry>) -> Unit,
    onVideoMore: (VideoEntry) -> Unit,
    nowPlayingIsrc: String?,
    onLoadMore: (SearchScope) -> Unit,
) {
    val artists = pages.artists.items.ifEmpty { overview.artists }
    val albums = pages.albums.items.ifEmpty { overview.albums }
    val playlists = pages.playlists.items.ifEmpty { overview.playlists }
    val videos = pages.videos.items.ifEmpty { overview.videos }

    when (scope) {
        SearchScope.TOP -> {
            overview.top?.let { top ->
                item(key = "top-result") {
                    TopResultCard(top, onArtist, onSong, onAlbum, onPlaylist, { onVideo(it, videos) }, onVideoMore, nowPlayingIsrc)
                }
            }
            if (songs.isNotEmpty()) {
                item(key = "top-songs-header") { SectionHeader("Songs", if (songs.size > TOP_SONG_PREVIEW) ({ onScope(SearchScope.SONGS) }) else null) }
                itemsIndexed(songs.take(TOP_SONG_PREVIEW), key = { i, t -> "top-song-${t.isrc}#$i" }) { _, track -> resultCell(track) }
            }
            if (videos.isNotEmpty()) {
                item(key = "top-videos") {
                    Column {
                        SectionHeader("Videos", { onScope(SearchScope.VIDEOS) })
                        val shelf = videos.take(CAROUSEL_PREVIEW)
                        VideoShelf(
                            faces = shelf.map { it.face() },
                            cardWidth = ShelfVideoWidth,
                            nowPlayingIsrc = nowPlayingIsrc,
                            onOpen = { onVideo(shelf[it], videos) },
                            onMore = { onVideoMore(shelf[it]) },
                        )
                    }
                }
            }
            if (artists.isNotEmpty()) {
                item(key = "top-artists") {
                    Column {
                        SectionHeader("Artists", { onScope(SearchScope.ARTISTS) })
                        LazyRow(
                            modifier = Modifier.elasticRow(),
                            contentPadding = PaddingValues(horizontal = DiscoverInset),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(artists.take(CAROUSEL_PREVIEW), key = { it.id }) { a ->
                                CarouselCard(a.name, artistSubtitle(a), a.imageUrl, circle = true) { onArtist(a) }
                            }
                        }
                    }
                }
            }
            if (albums.isNotEmpty()) {
                item(key = "top-albums") {
                    Column {
                        SectionHeader("Albums", { onScope(SearchScope.ALBUMS) })
                        LazyRow(
                            modifier = Modifier.elasticRow(),
                            contentPadding = PaddingValues(horizontal = DiscoverInset),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(albums.take(CAROUSEL_PREVIEW), key = { it.id }) { a ->
                                CarouselCard(a.title, albumSubtitle(a), a.imageUrl, circle = false) { onAlbum(a) }
                            }
                        }
                    }
                }
            }
            if (playlists.isNotEmpty()) {
                item(key = "top-playlists") {
                    Column {
                        SectionHeader("Playlists", { onScope(SearchScope.PLAYLISTS) })
                        LazyRow(
                            modifier = Modifier.elasticRow(),
                            contentPadding = PaddingValues(horizontal = DiscoverInset),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(playlists.take(CAROUSEL_PREVIEW), key = { it.id }) { p ->
                                CarouselCard(p.title, playlistSubtitle(p), p.imageUrl, circle = false) { onPlaylist(p) }
                            }
                        }
                    }
                }
            }
        }

        SearchScope.SONGS, SearchScope.LYRICS -> {
            if (wide) {
                itemsIndexed(songs.chunked(2), key = { i, pair -> "song-${pair.first().isrc}#$i" }) { _, pair ->
                    Row(Modifier.fillMaxWidth()) {
                        pair.forEach { track -> Box(Modifier.weight(1f)) { resultCell(track) } }
                        if (pair.size == 1) Box(Modifier.weight(1f)) {}
                    }
                }
            } else {
                itemsIndexed(songs, key = { i, t -> "song-${t.isrc}#$i" }) { _, track -> resultCell(track) }
            }
            if (songs.isEmpty()) emptyScope("songs", overview) else loadMoreFooter(scope, pages.songs, onLoadMore)
        }

        SearchScope.VIDEOS -> {
            val perRow = if (wide) 2 else 1
            val large = if (wide) LARGE_VIDEOS + 1 else LARGE_VIDEOS
            items(videos.take(large).chunked(perRow), key = { "video-${it.first().videoId}" }) { row ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = DiscoverInset).padding(top = 6.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    row.forEach { v ->
                        VideoFeedCard(
                            face = v.face(),
                            playing = nowPlayingIsrc == v.track.isrc,
                            onClick = { onVideo(v, videos) },
                            onMore = { onVideoMore(v) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (wide && row.size == 1) Box(Modifier.weight(1f)) {}
                }
            }
            items(videos.drop(large).chunked(perRow), key = { "video-row-${it.first().videoId}" }) { row ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    row.forEach { v ->
                        VideoRow(
                            face = v.face(),
                            playing = nowPlayingIsrc == v.track.isrc,
                            onClick = { onVideo(v, videos) },
                            onMore = { onVideoMore(v) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (wide && row.size == 1) Box(Modifier.weight(1f)) {}
                }
            }
            if (videos.isEmpty()) emptyScope("videos", overview) else loadMoreFooter(scope, pages.videos, onLoadMore)
        }

        SearchScope.ARTISTS -> {
            items(artists, key = { "artist-${it.id}" }) { a -> EntryRow(a.name, artistSubtitle(a), a.imageUrl, true, isVerifiedArtist(a.fans)) { onArtist(a) } }
            if (artists.isEmpty()) emptyScope("artists", overview) else loadMoreFooter(scope, pages.artists, onLoadMore)
        }

        SearchScope.ALBUMS -> {
            items(albums, key = { "album-${it.id}" }) { a -> EntryRow(a.title, albumSubtitle(a), a.imageUrl, false, false) { onAlbum(a) } }
            if (albums.isEmpty()) emptyScope("albums", overview) else loadMoreFooter(scope, pages.albums, onLoadMore)
        }

        SearchScope.PLAYLISTS, SearchScope.VIBES -> {
            items(playlists, key = { "playlist-${it.id}" }) { p -> EntryRow(p.title, playlistSubtitle(p), p.imageUrl, false, false) { onPlaylist(p) } }
            if (playlists.isEmpty()) emptyScope("playlists", overview) else loadMoreFooter(scope, pages.playlists, onLoadMore)
        }
    }
}

private fun LazyListScope.emptyScope(
    what: String,
    overview: SearchOverview,
) {
    item(key = "none-$what") {
        Box(Modifier.fillMaxWidth().padding(vertical = 56.dp, horizontal = 32.dp), contentAlignment = Alignment.Center) {
            if (overview.isFinal) {
                Text(
                    "No $what for \u201C${overview.intent.raw}\u201D",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
            } else {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = ink(0.5f))
            }
        }
    }
}

private fun LazyListScope.loadMoreFooter(
    scope: SearchScope,
    page: PagedList<*>,
    onLoadMore: (SearchScope) -> Unit,
) {
    if (page.exhausted) return
    item(key = "more-${scope.name}") {
        LaunchedEffect(page.items.size, page.failed) { if (!page.failed) onLoadMore(scope) }
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            if (page.failed) {
                Pill("Couldn\u2019t load more \u00B7 Retry", false) { onLoadMore(scope) }
            } else {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = ink(0.5f))
            }
        }
    }
}
