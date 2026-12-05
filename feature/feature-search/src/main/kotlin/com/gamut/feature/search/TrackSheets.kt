package com.gamut.feature.search

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import com.gamut.core.designsystem.SheetActionRow
import com.gamut.core.designsystem.SheetAddedMark
import com.gamut.core.designsystem.SheetBadge
import com.gamut.core.designsystem.SheetCard
import com.gamut.core.designsystem.SheetCardDivider
import com.gamut.core.designsystem.SheetCoverRow
import com.gamut.core.designsystem.SheetCover
import com.gamut.core.designsystem.SheetCreateRow
import com.gamut.core.designsystem.SheetEmpty
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.SheetPrimaryButton
import com.gamut.core.designsystem.SheetTile
import com.gamut.core.designsystem.sheetContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamut.core.designsystem.ArtImage
import com.gamut.core.designsystem.CoverPalette
import com.gamut.core.designsystem.ExplicitMark
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.GamutSheetShape
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.collectIsPulsedAsState
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.squareArtUrl
import com.gamut.core.designsystem.thumbnailBorder
import com.gamut.core.model.Track
import com.gamut.core.designsystem.focusRing

internal val SheetShape = GamutSheetShape

data class TrackPlaylistOption(
    val id: String,
    val name: String,
    val coverUrl: String?,
    val trackCount: Int? = null,
    val contains: Boolean = false,
    val trackIsrcs: Set<String> = emptySet(),
)

val LocalPlaylistRemove = staticCompositionLocalOf<(Track, String) -> Unit> { { _, _ -> } }

val LocalPlaylistCreate = staticCompositionLocalOf<(String, Track) -> Unit> { { _, _ -> } }

internal fun Modifier.bounceClick(onClick: () -> Unit): Modifier =
    composed {
        val source = remember { MutableInteractionSource() }
        val pressed by source.collectIsPressedAsState()
        val pulsed by source.collectIsPulsedAsState()
        val hovered by source.collectIsHoveredAsState()
        val scale by animateFloatAsState(
            targetValue = if (pulsed) 0.97f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            label = "bounce",
        )
        val tint by animateColorAsState(
            targetValue =
                ink().copy(
                    alpha =
                        if (pressed) {
                            0.10f
                        } else if (hovered) {
                            0.06f
                        } else {
                            0f
                        },
                ),
            animationSpec = tween(140),
            label = "tint",
        )
        this
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }.clip(RoundedCornerShape(16.dp))
            .background(tint)
            .hoverable(source)
            .focusRing(RoundedCornerShape(16.dp))
            .clickable(interactionSource = source, indication = null, onClick = onClick)
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrackActionsSheet(
    track: Track,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onGoToArtist: (() -> Unit)?,
) {
    GamutSheet(onDismiss = onDismiss, scrollable = true) {
        Column(Modifier.sheetContent(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TrackHero(track)
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SheetTile(
                    icon = if (isFavorite) TablerIcons.HeartFilled else TablerIcons.Heart,
                    label = if (isFavorite) "Added to favorites" else "Add to favorites",
                    onClick = onToggleFavorite,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    selected = isFavorite,
                                    )
                SheetTile(
                    icon = TablerIcons.ListPlus,
                    label = "Add to playlist",
                    onClick = onAddToPlaylist,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            SheetCard {
                SheetActionRow(TablerIcons.Share, "Share", onShare)
                if (onGoToArtist != null) {
                    SheetCardDivider()
                    SheetActionRow(TablerIcons.CircleUser, "Go to artist", onGoToArtist)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StationActionsSheet(
    item: DiscoverItem,
    badge: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onAddToFavorites: () -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    GamutSheet(onDismiss = onDismiss, scrollable = true) {
        Column(Modifier.sheetContent(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetHeader(
                title = item.title.ifBlank { item.subtitle },
                subtitle = item.subtitle.takeIf { it.isNotBlank() && it != item.title },
                eyebrow = badge,
                card = true,
                leading = {
                    SheetCover(
                        url = item.imageUrl.takeIf { it.isNotBlank() }?.let { squareArtUrl(it, 256) },
                        size = 64.dp,
                    )
                },
            )
            SheetPrimaryButton("Play", onPlay, icon = TablerIcons.Play)
            SheetCard {
                SheetActionRow(
                    icon = TablerIcons.Heart,
                    label = if (busy) "Adding\u2026" else "Add songs to favorites",
                    onClick = { if (!busy) onAddToFavorites() },
                    enabled = !busy,
                )
                SheetCardDivider()
                SheetActionRow(
                    icon = TablerIcons.ListPlus,
                    label = "Add songs to playlist",
                    onClick = { if (!busy) onAddToPlaylist() },
                    enabled = !busy,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StationPlaylistSheet(
    playlists: List<TrackPlaylistOption>,
    @Suppress("UNUSED_PARAMETER") accent: Color,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    GamutSheet(onDismiss = onDismiss) {
        if (playlists.isEmpty()) {
            Column(Modifier.sheetContent(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetHeader("Add to playlist")
                SheetEmpty(
                    icon = TablerIcons.Playlist,
                    title = "No playlists yet",
                    body = "Create a playlist in your library first.",
                )
            }
            return@GamutSheet
        }
        LazyColumn(
            Modifier.navigationBarsPadding().imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { SheetHeader(title = "Add to playlist", subtitle = "Every song of this station goes in") }
            items(playlists, key = { it.id }) { p ->
                SheetCoverRow(
                    title = p.name,
                    subtitle = p.trackCount?.let { if (it == 1) "1 song" else "$it songs" },
                    coverUrl = p.coverUrl,
                    fallbackIcon = TablerIcons.Playlist,
                    onClick = { onPick(p.id) },
                    trailing = { SheetAddedMark(on = false) },
                )
            }
        }
    }
}

@Composable
private fun TrackHero(track: Track) {
    SheetHeader(
        title = track.title,
        subtitle = track.artist,
        eyebrow = if (track.isExplicit == true) "Explicit" else null,
        card = true,
        leading = { SheetCover(remember(track.albumArtUrl) { squareArtUrl(track.albumArtUrl, 256) }, size = 64.dp) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SavedInSheet(
    track: Track,
    playlists: List<TrackPlaylistOption>,
    @Suppress("UNUSED_PARAMETER") accent: Color,
    showFavorites: Boolean,
    onAddToPlaylist: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val removeFromPlaylist = LocalPlaylistRemove.current
    val createPlaylist = LocalPlaylistCreate.current
    val ticked =
        remember {
            mutableStateListOf<String>().apply { addAll(playlists.filter { it.contains || track.isrc in it.trackIsrcs }.map { it.id }) }
        }
    GamutSheet(onDismiss = onDismiss) {
        LazyColumn(
            Modifier.navigationBarsPadding().imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                SheetHeader(
                    title = if (showFavorites) "Saved in" else "Add to playlist",
                    subtitle = track.title,
                    leading = if (showFavorites) ({ SheetBadge(TablerIcons.CircleCheck, size = 44.dp, fill = ink(0.16f)) }) else null,
                )
            }
            if (showFavorites) {
                item {
                    SheetCoverRow(
                        title = "Favorites",
                        subtitle = "Liked songs",
                        selected = true,
                        fallbackIcon = TablerIcons.HeartFilled,
                        onClick = {},
                        trailing = { SheetBadge(TablerIcons.Check, size = 34.dp, fill = ink(0.2f)) },
                    )
                }
            }
            if (playlists.isEmpty()) {
                item(key = "no-playlists") {
                    SheetEmpty(
                        icon = TablerIcons.Playlist,
                        title = "No playlists yet",
                        body = "Make one and this song goes straight in.",
                    )
                }
                item(key = "create-playlist") {
                    SheetCreateRow("Create playlist", "Playlist name", onCreate = { name ->
                        createPlaylist(name, track)
                        onDismiss()
                    })
                }
            }
            items(playlists, key = { it.id }) { p ->
                val checked = p.id in ticked
                SheetCoverRow(
                    title = p.name,
                    subtitle = p.trackCount?.let { if (it == 1) "1 song" else "$it songs" },
                    coverUrl = p.coverUrl,
                    selected = checked,
                    fallbackIcon = TablerIcons.Playlist,
                    onClick = {
                        if (checked) {
                            ticked.remove(p.id)
                            removeFromPlaylist(track, p.id)
                        } else {
                            ticked.add(p.id)
                            onAddToPlaylist(p.id)
                        }
                    },
                    trailing = { SheetAddedMark(checked) },
                )
            }
        }
    }
}
