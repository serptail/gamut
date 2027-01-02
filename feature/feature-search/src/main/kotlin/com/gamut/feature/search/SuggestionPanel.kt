package com.gamut.feature.search

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamut.core.designsystem.ArtImage
import com.gamut.core.designsystem.ExplicitMark
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.elasticRow
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.pressScale
import com.gamut.core.designsystem.squareArtUrl
import com.gamut.core.designsystem.thumbnailBorder

private val LeadSize = 48.dp
private val TextLeadSize = 40.dp
private val VideoLeadWidth = 84.dp
private val SuggestedVideoWidth = 208.dp

private const val ROWS_BEFORE_VIDEOS = 5

private fun LazyItemScope.settling(): Modifier =
    Modifier.animateItem(fadeInSpec = tween(140), placementSpec = GamutMotion.itemPlacement, fadeOutSpec = tween(80))

internal fun LazyListScope.suggestionItems(
    typed: String,
    page: SuggestionPage,
    now: Long,
    nowPlayingIsrc: String?,
    onOpen: (Suggestion) -> Unit,
    onFill: (String) -> Unit,
    onSearch: () -> Unit,
) {
    page.best?.let { best ->
        item(key = "sg-best-${best.key}", contentType = "best") {
            BestSuggestion(best, now, settling(), onClick = { onOpen(best) })
        }
    }
    val above = page.rows.take(ROWS_BEFORE_VIDEOS)
    items(above, key = { "sg-${it.key}" }, contentType = { it::class }) { s ->
        Box(settling().padding(horizontal = 12.dp)) { SuggestionRow(s, typed, now, onOpen, onFill) }
    }
    if (page.videos.isNotEmpty()) {
        item(key = "sg-videos", contentType = "videos") {
            Column(settling().padding(top = 10.dp, bottom = 12.dp)) {
                ShelfTitle("Videos")
                VideoShelf(
                    faces = page.videos.map { it.face() },
                    cardWidth = SuggestedVideoWidth,
                    nowPlayingIsrc = nowPlayingIsrc,
                    onOpen = { onOpen(page.videos[it]) },
                )
            }
        }
    }
    items(page.rows.drop(ROWS_BEFORE_VIDEOS), key = { "sg-${it.key}" }, contentType = { it::class }) { s ->
        Box(settling().padding(horizontal = 12.dp)) { SuggestionRow(s, typed, now, onOpen, onFill) }
    }
    item(key = "sg-all", contentType = "all") {
        Box(settling().padding(horizontal = 12.dp)) { SeeAllRow(typed.trim(), onSearch) }
    }
}

@Composable
internal fun ShelfTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
        color = TextPrimary,
        modifier = modifier.padding(start = DiscoverInset, end = DiscoverInset, bottom = 10.dp),
    )
}

@Composable
private fun BestSuggestion(
    s: Suggestion,
    now: Long,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val circle = s is Suggestion.Artist
    val shape = if (circle) CircleShape else RoundedCornerShape(12.dp)
    InteractiveSurface(
        shape = CardShapeLarge,
        pressedScale = 0.97f,
        onClick = onClick,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)
                .background(ink(0.06f), CardShapeLarge),
        contentPadding = PaddingValues(12.dp),
    ) { _ ->
        ArtImage(
            url = remember(s) { squareArtUrl(s.picture(), 320) },
            modifier = Modifier.size(76.dp).clip(shape).thumbnailBorder(shape),
            fallback = { ArtworkFallbackIcon() },
        )
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    s.shownName(),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (s is Suggestion.Artist && isVerifiedArtist(s.fans)) VerifiedBadge(Modifier.padding(start = 6.dp), size = 18.dp)
            }
            SuggestionSubtitle(s, now, Modifier.padding(top = 2.dp))
        }
        if (s is Suggestion.Song) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(ink(0.92f)), contentAlignment = Alignment.Center) {
                Icon(TablerIcons.Play, null, tint = onInk(), modifier = Modifier.size(18.dp))
            }
        } else {
            Icon(TablerIcons.ChevronRight, null, tint = ink(0.4f), modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun SuggestionSubtitle(
    s: Suggestion,
    now: Long,
    modifier: Modifier = Modifier,
) {
    val text = remember(s, now) { SuggestionLabels.of(s, now) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (s is Suggestion.Song) {
            if (s.favorite) {
                Icon(
                    TablerIcons.HeartFilled,
                    null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 5.dp).size(12.dp),
                )
            }
            ExplicitMark(s.explicit, ink(0.6f))
        }
        Text(
            text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun SuggestionRow(
    s: Suggestion,
    typed: String,
    now: Long,
    onOpen: (Suggestion) -> Unit,
    onFill: (String) -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    val plain = s is Suggestion.Text || s is Suggestion.Tag
    InteractiveSurface(
        shape = RowShape,
        pressedScale = 0.98f,
        onClick = { onOpen(s) },
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = if (plain) 4.dp else 6.dp),
    ) { _ ->
        Box(Modifier.width(if (s is Suggestion.Video) VideoLeadWidth else LeadSize), contentAlignment = Alignment.Center) {
            SuggestionLead(s)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text =
                        if (s is Suggestion.Text && s.origin == Suggestion.Origin.COMPLETION) {
                            completed(s.text, typed, ink(0.55f))
                        } else {
                            AnnotatedString(s.shownName())
                        },
                    style =
                        MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 16.sp,
                            lineHeight = 21.sp,
                            fontWeight = if (plain) FontWeight.Medium else FontWeight.SemiBold,
                        ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (s is Suggestion.Artist && isVerifiedArtist(s.fans)) VerifiedBadge(Modifier.padding(start = 5.dp), size = 15.dp)
            }
            if (s !is Suggestion.Text) SuggestionSubtitle(s, now)
        }
        when {
            onRemove != null -> RowIconButton(TablerIcons.Close, "Remove from recent searches", ink(0.45f), onRemove)

            s is Suggestion.Text ->
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .bounceClickable(
                            role = Role.Button,
                            onClickLabel = "Use suggestion",
                            onClick = { onFill(s.text) },
                            focusShape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) { Icon(TablerIcons.ArrowUp, null, tint = ink(0.4f), modifier = Modifier.size(18.dp).rotate(-45f)) }
        }
    }
}

@Composable
private fun SuggestionLead(s: Suggestion) {
    when (s) {
        is Suggestion.Text -> GlyphLead(if (s.origin == Suggestion.Origin.RECENT) TablerIcons.History else TablerIcons.Search)
        is Suggestion.Tag -> GlyphLead(TablerIcons.Tag)
        is Suggestion.Video -> {
            val shape = RoundedCornerShape(8.dp)
            VideoStill(
                videoId = s.videoId,
                modifier = Modifier.size(VideoLeadWidth, VideoLeadWidth / VIDEO_ASPECT).clip(shape).thumbnailBorder(shape),
                large = false,
            )
        }
        is Suggestion.Artist, is Suggestion.Song, is Suggestion.Album -> {
            val shape = if (s is Suggestion.Artist) CircleShape else ThumbShape
            ArtImage(
                url = remember(s) { squareArtUrl(s.picture(), 160) },
                modifier = Modifier.size(LeadSize).clip(shape).thumbnailBorder(shape),
                fallback = { ArtworkFallbackIcon() },
            )
        }
    }
}

@Composable
private fun GlyphLead(icon: ImageVector) {
    Box(Modifier.size(TextLeadSize).clip(CircleShape).background(ink(0.07f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = ink(0.7f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SeeAllRow(
    typed: String,
    onClick: () -> Unit,
) {
    InteractiveSurface(
        shape = RowShape,
        pressedScale = 0.98f,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) { _ ->
        Box(Modifier.width(LeadSize), contentAlignment = Alignment.Center) { GlyphLead(TablerIcons.Search) }
        Text(
            buildAnnotatedString {
                append("See all results for ")
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("\u201C$typed\u201D") }
            },
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 21.sp),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
        )
    }
}

@Composable
internal fun CorrectionRow(
    correction: String,
    onPick: () -> Unit,
) {
    Text(
        buildAnnotatedString {
            append("Did you mean ")
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) { append(correction) }
            append("?")
        },
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
        color = TextSecondary,
        modifier =
            Modifier
                .fillMaxWidth()
                .pressScale(onClick = onPick, scaleDown = 0.98f)
                .padding(horizontal = DiscoverInset, vertical = 10.dp),
    )
}

@Composable
internal fun YourArtistsRow(
    artists: List<Suggestion.Artist>,
    onOpen: (Suggestion.Artist) -> Unit,
) {
    Column(Modifier.padding(top = 8.dp, bottom = 8.dp)) {
        ShelfTitle("Your artists")
        LazyRow(
            modifier = Modifier.fillMaxWidth().elasticRow(),
            contentPadding = PaddingValues(horizontal = DiscoverInset),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(artists, key = { it.key }) { a ->
                Column(
                    Modifier.width(72.dp).pressScale(onClick = { onOpen(a) }, scaleDown = 0.94f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ArtImage(
                        url = remember(a.imageUrl) { squareArtUrl(a.imageUrl, 320) },
                        modifier = Modifier.size(72.dp).clip(CircleShape).thumbnailBorder(CircleShape),
                        fallback = { ArtworkFallbackIcon() },
                    )
                    Text(
                        a.name,
                        style =
                            MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
                        color = ink(0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
                    )
                }
            }
        }
    }
}

private fun Suggestion.picture(): String? =
    when (this) {
        is Suggestion.Artist -> imageUrl
        is Suggestion.Song -> imageUrl
        is Suggestion.Album -> imageUrl
        else -> null
    }

private fun Suggestion.shownName(): String =
    when (this) {
        is Suggestion.Text -> text
        is Suggestion.Artist -> name
        is Suggestion.Song -> title
        is Suggestion.Album -> title
        is Suggestion.Video -> title
        is Suggestion.Tag -> label
    }

private fun completed(
    text: String,
    typed: String,
    known: Color,
): AnnotatedString {
    val needle = typed.trim()
    if (needle.isEmpty() || !text.startsWith(needle, ignoreCase = true) || needle.length >= text.length) return AnnotatedString(text)
    return buildAnnotatedString {
        withStyle(SpanStyle(color = known)) { append(text.substring(0, needle.length)) }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(text.substring(needle.length)) }
    }
}

@Composable
internal fun TrendingSearchRow(
    rank: Int,
    item: DiscoverItem,
    onClick: () -> Unit,
) {
    InteractiveSurface(
        shape = RowShape,
        pressedScale = 0.98f,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    ) { _ ->
        Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterStart) {
            Text(
                rank.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (rank <= 3) FontWeight.SemiBold else FontWeight.Normal),
                color = if (rank <= 3) TextPrimary else TextTertiary,
            )
        }
        ArtImage(
            url = remember(item.imageUrl) { squareArtUrl(item.imageUrl, 160) },
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
            fallback = { ArtworkFallbackIcon() },
        )
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleMedium,
                color = ink(0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                item.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
