package com.gamut.feature.search

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamut.core.designsystem.ArtImage
import com.gamut.core.designsystem.ExplicitMark
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.NowPlayingBars
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.elasticRow
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.pressScale
import com.gamut.core.designsystem.rememberCoverPalette
import com.gamut.core.designsystem.squareArtUrl
import com.gamut.core.model.Track
import kotlin.math.absoluteValue

internal val DiscoverInset: Dp = 20.dp

private const val HERO_COUNT = 6
private const val HERO_ASPECT = 0.72f
private val HeroShape = RoundedCornerShape(28.dp)
private val HeroArtShape = RoundedCornerShape(18.dp)
private val HeroCoverInset = 10.dp
private val HeroCoverShape = RoundedCornerShape(24.dp)
private val HeroPagePeek = 28.dp
private val StationCardSize = 156.dp

private val MoodCardWidth = 172.dp
private val MoodCardHeight = 96.dp
private val MoodGap = 12.dp
private val TileShape = RoundedCornerShape(10.dp)
private val MoodShape = RoundedCornerShape(18.dp)

private fun moodColors(mood: Mood): Pair<Color, Color> = Color(mood.from) to Color(mood.to)

internal fun LazyListScope.discoverMoods(
    state: DiscoverState,
    loadingId: String?,
    onStation: (DiscoverItem) -> Unit,
    onStationLongClick: (DiscoverItem) -> Unit = {},
) {
    val section = state.feed.firstOrNull { it.kind == FeedKind.MOODS } ?: return
    val moods = section.items.mapNotNull { item -> Mood.bySlug(item.id.substringAfterLast(':'))?.let { item to it } }
    if (moods.isEmpty()) return
    item(key = "moods-title") { DiscoverSectionTitle(section.title, section.subtitle) }
    item(key = "moods-grid") {
        LazyHorizontalGrid(
            rows = GridCells.Fixed(2),
            modifier = Modifier.fillMaxWidth().height(MoodCardHeight * 2 + MoodGap),
            contentPadding = PaddingValues(horizontal = DiscoverInset),
            horizontalArrangement = Arrangement.spacedBy(MoodGap),
            verticalArrangement = Arrangement.spacedBy(MoodGap),
        ) {
            itemsIndexed(moods, key = { _, pair -> pair.first.id }) { _, (item, mood) ->
                MoodCard(
                    label = item.title,
                    colors = moodColors(mood),
                    cover = item.imageUrl.takeIf { it.isNotBlank() },
                    loading = item.id == loadingId,
                    modifier = Modifier.pressScale(onClick = { onStation(item) }, scaleDown = 0.96f, onLongClick = { onStationLongClick(item) }),
                )
            }
        }
    }
}

@Composable
internal fun MoodCard(
    label: String,
    colors: Pair<Color, Color>,
    cover: String?,
    loading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val (from, to) = colors
    Box(
        modifier
            .width(MoodCardWidth)
            .height(MoodCardHeight)
            .clip(MoodShape)
            .background(Brush.linearGradient(listOf(from, to)))
            .semantics { contentDescription = "$label mood station" },
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 14.dp, top = 14.dp).width(92.dp),
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 10.dp, y = 10.dp)
                .size(72.dp)
                .graphicsLayer {
                    rotationZ = 14f
                    shadowElevation = 10.dp.toPx()
                    shape = RoundedCornerShape(10.dp)
                    clip = true
                },
        ) {
            if (cover != null) {
                ArtImage(
                    url = squareArtUrl(cover, 200),
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(to.copy(alpha = 0.9f), blendMode = BlendMode.Color)
                            },
                )
            } else {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(Color.White.copy(alpha = 0.2f))
                    drawCircle(Color.Black.copy(alpha = 0.35f), radius = size.width * 0.36f)
                    drawCircle(to, radius = size.width * 0.1f)
                }
            }
        }
        if (loading) {
            CircularProgressIndicator(
                Modifier.align(Alignment.TopEnd).padding(10.dp).size(18.dp),
                color = Color.White,
                strokeWidth = 2.dp,
            )
        }
    }
}

private enum class HeroKind { RELEASE, STATION, TRACK }

private class HeroEntry(
    val item: DiscoverItem,
    val kind: HeroKind,
    val eyebrow: String,
)

private fun personalLead(state: DiscoverState): List<DiscoverItem> =
    state.feed
        .filter { it.kind == FeedKind.TOP_PICKS }
        .flatMap { it.items }
        .filter { it.imageUrl.isNotBlank() && it.id.startsWith(FeedRepository.DEEZER_ALBUM_PREFIX) }
        .take(1)

private fun heroEyebrow(entry: HeroEntry): String {
    if (entry.kind != HeroKind.RELEASE) return entry.eyebrow
    val artist = entry.item.subtitle.substringBefore(" \u00B7 ").trim()
    return if (artist.isEmpty()) "New release" else "New from $artist"
}

internal fun LazyListScope.discoverHero(
    state: DiscoverState,
    nowPlayingIsrc: String?,
    onStation: (DiscoverItem) -> Unit,
    onAlbum: (DiscoverItem) -> Unit,
    onTrack: (Track, List<Track>) -> Unit,
) {
    val trending = state.tabs.firstOrNull()?.items.orEmpty().filter { it.track != null }
    val personal = personalLead(state)
    val entries =
        personal.map { item ->
            HeroEntry(item, if (item.id.startsWith(FeedRepository.DEEZER_ALBUM_PREFIX)) HeroKind.RELEASE else HeroKind.STATION, item.meta.orEmpty())
        } +
            trending
                .filter { it.imageUrl.isNotBlank() }
                .take(HERO_COUNT - personal.size)
                .mapIndexed { index, item -> HeroEntry(item, HeroKind.TRACK, "#${index + 1} Trending") }
    if (entries.isEmpty()) return
    item(key = "hero-title") { DiscoverSectionTitle("New and trending") }
    item(key = "hero") {
        val queue = remember(trending) { trending.mapNotNull { it.track } }
        HeroCarousel(entries, nowPlayingIsrc) { entry ->
            when (entry.kind) {
                HeroKind.RELEASE -> onAlbum(entry.item)
                HeroKind.STATION -> onStation(entry.item)
                HeroKind.TRACK -> entry.item.track?.let { onTrack(it, queue) }
            }
        }
    }
}

@Composable
private fun HeroCarousel(
    entries: List<HeroEntry>,
    nowPlayingIsrc: String?,
    onClick: (HeroEntry) -> Unit,
) {
    val pager = rememberPagerState(pageCount = { entries.size })
    val current = pager.currentPage.coerceIn(0, entries.lastIndex)
    Column {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = HeroPagePeek),
            pageSpacing = 14.dp,
            key = { entries[it].item.id },
            modifier = Modifier.padding(top = 4.dp).elasticRow(),
        ) { page ->
            val entry = entries[page]
            val playing = entry.item.track?.isrc != null && entry.item.track?.isrc == nowPlayingIsrc
            HeroCover(
                item = entry.item,
                eyebrow = heroEyebrow(entry),
                cta = if (entry.kind == HeroKind.RELEASE) "Open album" else "Play",
                isPlaying = playing,
                onClick = { onClick(entry) },
                modifier =
                    Modifier.graphicsLayer {
                        val distance = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                        val scale = 1f - 0.08f * distance
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - 0.45f * distance
                    },
            )
        }
        if (entries.size > 1) {
            Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.Center) {
                PagerDashes(entries.size, current, MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/** Bare, wide cover for the Discover carousel: no card or bubble behind it, just the art with text underneath. */
@Composable
private fun HeroCover(
    item: DiscoverItem,
    eyebrow: String,
    cta: String,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val art = remember(item.imageUrl) { squareArtUrl(item.imageUrl, 800) }
    Column(
        modifier
            .fillMaxWidth()
            .pressScale(onClick = onClick, scaleDown = 0.98f, focusCorner = 24.dp)
            .semantics { contentDescription = "$cta ${item.title}" },
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            ArtImage(
                url = art,
                modifier = Modifier.fillMaxSize().clip(HeroCoverShape),
                contentDescription = item.title,
                fallback = { ArtworkFallbackIcon() },
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(HeroCoverShape)
                    .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.35f))),
            )
            Text(
                eyebrow,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 11.dp, vertical = 5.dp),
            )
            Box(Modifier.align(Alignment.BottomEnd).padding(14.dp)) { HeroButton(isPlaying, art) }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            ExplicitMark(item.track?.isExplicit, ink(0.6f), size = 18.dp)
            Text(
                item.title,
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 22.sp, lineHeight = 26.sp),
                color = ink(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            item.subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
            color = ink(0.6f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
internal fun HeroCard(
    item: DiscoverItem,
    eyebrow: String,
    cta: String,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    aspect: Float = HERO_ASPECT,
    indicator: @Composable () -> Unit = {},
) {
    val art = remember(item.imageUrl) { squareArtUrl(item.imageUrl, 800) }
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .pressScale(onClick = onClick, scaleDown = 0.985f, focusCorner = 28.dp)
            .clip(HeroShape)
            .background(ink(0.05f))
            .border(1.dp, ink(0.08f), HeroShape)
            .semantics { contentDescription = "$cta ${item.title}" },
    ) {
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth().padding(start = HeroCoverInset, end = HeroCoverInset, top = HeroCoverInset, bottom = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                val side = minOf(maxWidth, maxHeight)
                Box(Modifier.size(side)) {
                    ArtImage(
                        url = art,
                        modifier = Modifier.fillMaxSize().clip(HeroArtShape).border(1.dp, ink(0.08f), HeroArtShape),
                        contentDescription = item.title,
                        fallback = { ArtworkFallbackIcon() },
                    )
                    Text(
                        eyebrow,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f))
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExplicitMark(item.track?.isExplicit, ink(0.6f), size = 18.dp)
                        Text(
                            item.title,
                            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 24.sp, lineHeight = 28.sp),
                            color = ink(),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        item.subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                        color = ink(0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(14.dp))
                HeroButton(isPlaying, art)
                indicator()
            }
        }
    }
}

@Composable
private fun HeroButton(
    playing: Boolean,
    art: String?,
) {
    val lightPage = ink().luminance() < 0.5f
    val palette = rememberCoverPalette(art, forceLight = lightPage)
    val fill by animateColorAsState(palette.accent, tween(300), label = "hero-button")
    val onButton = if (fill.luminance() > 0.45f) Color(0xFF121212) else Color.White
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(fill),
        contentAlignment = Alignment.Center,
    ) {
        if (playing) {
            NowPlayingBars(color = onButton)
        } else {
            Icon(TablerIcons.Play, null, tint = onButton, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun PagerDashes(
    count: Int,
    current: Int,
    color: Color,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val width by animateDpAsState(
                if (i == current) 18.dp else 4.dp,
                GamutMotion.springOf(response = 0.36f, bounce = 0.18f, threshold = 0.1.dp),
                label = "hero-dash",
            )
            Box(
                Modifier
                    .height(4.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(color.copy(alpha = if (i == current) 0.9f else 0.25f)),
            )
        }
    }
}

private val OnPastel = Color(0xFF121212)

private val PastelColors =
    listOf(0xFFF8A9BE, 0xFF8EE3CF, 0xFFFFD579, 0xFFAFC8FF, 0xFFC9B6F2, 0xFFFFB38A, 0xFFB5E48C, 0xFF9AD9F5, 0xFFF2A6E0, 0xFFE6CF8B).map { Color(it) }

private val TagColors =
    listOf(0xFFF4F24B, 0xFFD9D4FF, 0xFFB8F2E6, 0xFFFFC9D9, 0xFFFFD7A8, 0xFFC4E4FF, 0xFFE2F5A3, 0xFFFFB3A7).map { Color(it) }

private fun shelf(
    state: DiscoverState,
    family: String,
): Pair<FeedSection, List<DiscoverItem>>? {
    val section = state.feed.firstOrNull { it.kind == FeedKind.TOP_PICKS && it.id.substringBefore(':') == family } ?: return null
    val rows = section.items.filter { !it.id.startsWith(FeedRepository.DEEZER_ALBUM_PREFIX) && StationId.kindOf(it.id) != StationId.MOOD }
    return if (rows.isEmpty()) null else section to rows
}

internal fun LazyListScope.discoverStations(
    state: DiscoverState,
    loadingId: String?,
    onStation: (DiscoverItem) -> Unit,
    family: String,
    onStationLongClick: (DiscoverItem) -> Unit = {},
) {
    val (section, rows) = shelf(state, family) ?: return
    val first = family == "picks" || (family == "mixes" && shelf(state, "picks") == null)
    val title = if (family == "picks") "Made for you" else section.title
    item(key = "$family-title") { DiscoverSectionTitle(title, section.subtitle, topPadding = if (first) 4.dp else 32.dp) }
    item(key = "$family-rows") {
        LazyRow(
            modifier = Modifier.elasticRow(),
            contentPadding = PaddingValues(horizontal = DiscoverInset, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(rows, key = { _, row -> row.id }) { index, row ->
                StationCard(row, index, loading = row.id == loadingId, onLongClick = { onStationLongClick(row) }) { onStation(row) }
            }
        }
    }
}

internal fun stationBadge(item: DiscoverItem): String =
    if (item.meta == "Mix") {
        "MIX"
    } else when (StationId.kindOf(item.id)) {
        StationId.MIX -> "MIX"
        StationId.DISCOVER -> "DISCOVERY"
        StationId.ARTIST -> "RADIO"
        StationId.CHART -> "CHARTS"
        else -> item.meta.orEmpty().uppercase()
    }

@Composable
private fun StationCard(
    item: DiscoverItem,
    index: Int,
    loading: Boolean,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Box(Modifier.pressScale(onClick = onClick, scaleDown = 0.96f, onLongClick = onLongClick)) {
        StationCardBody(item, index, loading)
    }
}

internal fun stationCardIndex(
    state: DiscoverState,
    item: DiscoverItem,
): Int =
    state.feed
        .filter { it.kind == FeedKind.TOP_PICKS }
        .firstNotNullOfOrNull { section ->
            section.items
                .filter { !it.id.startsWith(FeedRepository.DEEZER_ALBUM_PREFIX) && StationId.kindOf(it.id) != StationId.MOOD }
                .indexOfFirst { it.id == item.id }
                .takeIf { it >= 0 }
        } ?: 0

@Composable
internal fun StationCardBody(
    item: DiscoverItem,
    index: Int,
    loading: Boolean = false,
) {
    val onCover = item.imageUrl.isNotBlank() && StationId.kindOf(item.id) != StationId.ARTIST
    Column(Modifier.width(StationCardSize)) {
        Box(Modifier.size(StationCardSize).clip(TileShape)) {
            if (onCover) CoverFace(item, index) else ColorFace(item, index)
            if (loading) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            item.subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BoxScope.CornerMark(color: Color) {
    Box(
        Modifier.align(Alignment.TopStart).padding(10.dp).size(24.dp).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center,
    ) {
        Icon(TablerIcons.Play, null, tint = OnPastel, modifier = Modifier.size(10.dp))
    }
}

@Composable
private fun BoxScope.CoverFace(
    item: DiscoverItem,
    index: Int,
) {
    val accent = TagColors[index % TagColors.size]
    ArtImage(url = squareArtUrl(item.imageUrl, 400), modifier = Modifier.fillMaxSize())
    CornerMark(accent)
    Row(Modifier.align(Alignment.BottomStart).padding(bottom = 14.dp).fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.width(8.dp).fillMaxHeight().background(lerp(accent, Color.White, 0.55f)))
        Box(Modifier.weight(1f).background(accent).padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
                color = OnPastel,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BoxScope.ColorFace(
    item: DiscoverItem,
    index: Int,
) {
    val color = PastelColors[index % PastelColors.size]
    val photos = item.images.ifEmpty { listOf(item.imageUrl).filter { it.isNotBlank() } }.take(3)
    Box(Modifier.fillMaxSize().background(color))
    CornerMark(Color.White)
    Text(
        stationBadge(item),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
        color = OnPastel,
        maxLines = 1,
        modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 14.dp),
    )
    photos.getOrNull(1)?.let { url ->
        ArtImage(
            url = squareArtUrl(url, 200),
            modifier = Modifier.align(Alignment.TopStart).offset(x = (-18).dp, y = 40.dp).size(56.dp).clip(CircleShape),
        )
    }
    photos.getOrNull(2)?.let { url ->
        ArtImage(
            url = squareArtUrl(url, 200),
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 18.dp, y = 40.dp).size(56.dp).clip(CircleShape),
        )
    }
    photos.getOrNull(0)?.let { url ->
        ArtImage(
            url = squareArtUrl(url, 300),
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = 28.dp)
                    .size(78.dp)
                    .border(3.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    .clip(CircleShape),
        )
    }
    val withPhotos = photos.isNotEmpty()
    Text(
        item.title.removeSuffix(" Radio"),
        style =
            MaterialTheme.typography.titleLarge.copy(
                fontSize = if (withPhotos) 17.sp else 22.sp,
                lineHeight = if (withPhotos) 20.sp else 26.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
        color = OnPastel,
        maxLines = if (withPhotos) 1 else 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
    )
}

@Composable
internal fun TopPicksSkeleton() {
    Row(
        Modifier.padding(horizontal = DiscoverInset, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        repeat(2) { Box(Modifier.size(StationCardSize).clip(TileShape).background(ink(0.06f))) }
    }
}
