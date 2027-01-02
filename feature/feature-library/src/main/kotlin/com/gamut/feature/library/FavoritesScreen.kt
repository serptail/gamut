package com.gamut.feature.library

import com.gamut.core.designsystem.SheetActionRow
import com.gamut.core.designsystem.SheetArtShape
import com.gamut.core.designsystem.SheetCard
import com.gamut.core.designsystem.SheetCardDivider
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.SheetPill
import com.gamut.core.designsystem.SheetPrimaryButton
import com.gamut.core.designsystem.gliding
import com.gamut.core.designsystem.sheetContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.bold.ArrowLeft
import com.adamglin.phosphoricons.bold.DotsThreeVertical
import com.adamglin.phosphoricons.bold.Shuffle
import com.adamglin.phosphoricons.fill.CheckCircle
import com.adamglin.phosphoricons.fill.Heart
import com.adamglin.phosphoricons.fill.Play
import com.gamut.core.designsystem.ArtistLine
import com.gamut.core.designsystem.ArtistPickerSheet
import com.gamut.core.designsystem.CoverTheme
import com.gamut.core.designsystem.ExplicitMark
import com.gamut.core.designsystem.FavoritesStyle
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.LocalFocusLive
import com.gamut.core.designsystem.LocalNavSettled
import com.gamut.core.designsystem.LocalNotifier
import com.gamut.core.designsystem.NowPlayingBars
import com.gamut.core.designsystem.ShareSheet
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.TransparentStatusBar
import com.gamut.core.designsystem.PressPulseSource
import com.gamut.core.designsystem.collectIsPulsedAsState
import com.gamut.core.designsystem.elasticColumn
import com.gamut.core.designsystem.glass
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.pressScale
import com.gamut.core.designsystem.splitArtists
import com.gamut.core.model.GroupedTrack
import com.gamut.core.model.Track
import com.gamut.core.model.VideoStill
import com.gamut.core.model.isVideo
import com.gamut.feature.resolver.DownloadState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private val PageInset = 20.dp
private val PageMaxWidth = 640.dp
private val BlockRadius = 22.dp
private val RowCover = 52.dp
private val RowCoverShape = RoundedCornerShape(12.dp)
private val PillShape = RoundedCornerShape(20.dp)
private val Bezel = Color(0xFF0E0E10)
private val SheetDestructive = Color(0xFFFF6B6B)

@Composable
fun FavoritesScreen(
    rows: List<GroupedTrack>,
    onBack: () -> Unit,
    onTrackSelected: (Track, List<Track>) -> Unit,
    onShuffle: (List<Track>) -> Unit = {},
    onRemove: (Track) -> Unit = {},
    onAddToPlaylist: ((Track) -> Unit)? = null,
    onReorder: (List<Track>) -> Unit = {},
    onUngroupAlbum: (String) -> Unit = {},
    onRemoveAlbum: (String) -> Unit = {},
    onTrackArtist: (Track) -> Unit = {},
    nowPlayingIsrc: String? = null,
    downloads: PlaylistDownloadsViewModel,
    style: FavoritesStyle = FavoritesStyle.Grouped,
    nowPlaying: @Composable () -> Unit = {},
) {
    val songs = remember(rows) { rows.map { it.track } }
    val entries = remember(rows) { buildEntries(rows) }
    val folds = rememberAlbumFolds()
    var albumMenuId by remember { mutableStateOf<String?>(null) }
    val downloadStates by downloads.states.collectAsStateWithLifecycle()
    val batch by downloads.batch.collectAsStateWithLifecycle()
    val remote = remember(songs) { songs.filter { !it.isLocal } }
    val localIsrcs = remember(songs) { songs.filter { it.isLocal }.map { it.isrc }.toSet() }
    val rowStates = remember(downloadStates, localIsrcs) { downloadStates - localIsrcs }
    val allStates = remember(rowStates, localIsrcs) { rowStates + localIsrcs.associateWith { DownloadState.Done } }
    val downloadUi = remember(songs, allStates) { playlistDownloadUi(songs.map { it.isrc }.distinct(), allStates) }
    val downloading = downloadUi.status == PlaylistDownloadStatus.Active

    var showManage by remember { mutableStateOf(false) }
    var menuTrack by remember { mutableStateOf<Track?>(null) }
    var shareTrack by remember { mutableStateOf<Track?>(null) }
    var artistPickTrack by remember { mutableStateOf<Track?>(null) }

    val palette = LocalCoverPalette.current
    val settled = LocalNavSettled.current
    val haptics = LocalHapticFeedback.current

    val beat = remember { Animatable(1f) }
    LaunchedEffect(songs.size) {
        beat.animateTo(1.26f, GamutMotion.press(true))
        beat.animateTo(1f, GamutMotion.recoil)
    }
    TransparentStatusBar(darkIcons = palette.isLight)

    val subtitle =
        if (downloading && batch.waitingForWifi) {
            "Waiting for Wi\u2011Fi \u00B7 mobile data downloads are off"
        } else if (downloading) {
            "Downloading ${minOf(downloadUi.done + 1, downloadUi.total)} of ${downloadUi.total}"
        } else {
            val totalMs = songs.sumOf { it.durationMs }
            (if (songs.size == 1) "1 song" else "${songs.size} songs") +
                if (totalMs > 0) " \u00B7 ${formatTotal(totalMs)}" else ""
        }

    val onDownloadClick: () -> Unit = {
        when (downloadUi.status) {
            PlaylistDownloadStatus.Idle -> {
                downloads.download(remote.filter { downloadStates[it.isrc] != DownloadState.Done }, label = "Favorites")
            }

            PlaylistDownloadStatus.Active -> {
                downloads.cancel(remote.map { it.isrc })
            }

            PlaylistDownloadStatus.Done -> {
                showManage = true
            }
        }
    }
    val openMenu: (Track) -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        menuTrack = it
    }
    val openAlbumMenu: (ListEntry.Album) -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        albumMenuId = it.id
    }
    val toggleAlbum: (ListEntry.Album) -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        folds.toggle(it.id)
    }

    CoverTheme(palette) {
        val accent = MaterialTheme.colorScheme.primary
        val wheel = style == FavoritesStyle.Wheel
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            FavoritesTopBar(
                onBack = onBack,
                hasSongs = songs.isNotEmpty(),
                onManage = { showManage = true },
                download = {
                    if (remote.isNotEmpty()) {
                        DownloadButton(ui = downloadUi, size = 40.dp, glyphSize = 24.dp, onClick = onDownloadClick)
                        Spacer(Modifier.width(4.dp))
                    }
                },
                middle = {
                    if (wheel) {
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Favorites",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = ink(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    PhosphorIcons.Fill.Heart,
                                    null,
                                    tint = accent,
                                    modifier =
                                        Modifier.padding(start = 8.dp).size(18.dp).graphicsLayer {
                                            scaleX = beat.value
                                            scaleY = beat.value
                                        },
                                )
                            }
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ink(0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (songs.isNotEmpty()) {
                            Row(
                                Modifier
                                    .pressScale(onClick = { onShuffle(songs) }, focusCorner = 999.dp)
                                    .clip(PillShape)
                                    .background(ink(0.95f))
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(PhosphorIcons.Bold.Shuffle, null, tint = palette.base, modifier = Modifier.size(16.dp))
                                Text(
                                    "Shuffle",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.base,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                },
            )

            when {
                songs.isEmpty() -> {
                    EmptyFavorites(beat = beat.value, tint = accent, modifier = Modifier.weight(1f))
                }

                !settled -> {
                    Spacer(Modifier.weight(1f))
                }

                wheel -> {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        FavoritesWheel(
                            entries = entries,
                            folds = folds,
                            downloadStates = rowStates,
                            nowPlayingIsrc = nowPlayingIsrc,
                            accent = accent,
                            onTrackClick = { onTrackSelected(it, songs) },
                            onTrackMenu = openMenu,
                            onAlbumToggle = toggleAlbum,
                            onAlbumMenu = openAlbumMenu,
                            onTrackArtist = onTrackArtist,
                            onCancelDownload = { if (!it.isLocal) downloads.cancel(listOf(it.isrc)) },
                            modifier = Modifier.widthIn(max = PageMaxWidth).fillMaxSize(),
                        )
                    }
                }

                else -> {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        FavoritesList(
                            songs = songs,
                            entries = entries,
                            folds = folds,
                            downloadStates = rowStates,
                            nowPlayingIsrc = nowPlayingIsrc,
                            accent = accent,
                            beat = beat.value,
                            subtitle = subtitle,
                            onPlay = { onTrackSelected(songs.first(), songs) },
                            onShuffle = { onShuffle(songs) },
                            onTrackClick = { onTrackSelected(it, songs) },
                            onTrackMenu = openMenu,
                            onAlbumToggle = toggleAlbum,
                            onAlbumMenu = openAlbumMenu,
                            onTrackArtist = onTrackArtist,
                            onCancelDownload = { if (!it.isLocal) downloads.cancel(listOf(it.isrc)) },
                            modifier = Modifier.widthIn(max = PageMaxWidth).fillMaxSize(),
                        )
                    }
                }
            }

            nowPlaying()
        }

        if (showManage) {
            ManageTracksSheet(
                title = "Manage favorites",
                removeDescription = "Remove from favorites",
                tracks = songs,
                downloadStates = allStates,
                onDismiss = { showManage = false },
                onReorder = onReorder,
                onRemove = onRemove,
                onDownloadAll = {
                    downloads.download(
                        remote.filter { downloadStates[it.isrc] != DownloadState.Done },
                        label = "Favorites",
                    )
                },
                onCancelDownloads = { downloads.cancel(remote.map { it.isrc }) },
                onRemoveDownloads = { downloads.remove(remote.map { it.isrc }) },
            )
        }

        val menuAlbum = albumMenuId?.let { id -> entries.firstOrNull { it is ListEntry.Album && it.id == id } as? ListEntry.Album }
        if (menuAlbum != null) {
            AlbumGroupMenu(
                album = menuAlbum,
                coverShape = RowCoverShape,
                removeLabel = "Remove from favorites",
                canMoveUp = canMoveAlbum(rows, menuAlbum.id, -1),
                canMoveDown = canMoveAlbum(rows, menuAlbum.id, 1),
                showMove = true,
                pendingDownloads = menuAlbum.tracks.count { !it.isLocal && downloadStates[it.isrc] != DownloadState.Done },
                onPlay = { onTrackSelected(menuAlbum.tracks.first(), menuAlbum.tracks) },
                onShuffle = { onShuffle(menuAlbum.tracks) },
                onDownload = {
                    downloads.download(
                        menuAlbum.tracks.filter { !it.isLocal && downloadStates[it.isrc] != DownloadState.Done },
                        label = menuAlbum.title,
                    )
                },
                onMoveUp = { reorderAlbum(rows, menuAlbum.id, -1)?.let(onReorder) },
                onMoveDown = { reorderAlbum(rows, menuAlbum.id, 1)?.let(onReorder) },
                onUngroup = { onUngroupAlbum(menuAlbum.id) },
                onRemove = { onRemoveAlbum(menuAlbum.id) },
                onDismiss = { albumMenuId = null },
            )
        }

        menuTrack?.let { track ->
            TrackActionsSheet(
                track = track,
                downloadState = rowStates[track.isrc],
                onDownload = { if (!track.isLocal) downloads.download(listOf(track)) },
                onRemoveDownload = { if (!track.isLocal) downloads.remove(listOf(track.isrc)) },
                onDismiss = { menuTrack = null },
                onPlay = { onTrackSelected(track, songs) },
                onShare = { shareTrack = track },
                onAddToPlaylist = onAddToPlaylist?.let { add -> { add(track) } },
                onGoToArtist = {
                    if (splitArtists(track.artist).size > 1) artistPickTrack = track else onTrackArtist(track)
                },
                onRemove = { onRemove(track) },
            )
        }
        artistPickTrack?.let { t ->
            ArtistPickerSheet(
                names = splitArtists(t.artist),
                albumTitle = t.album,
                onPick = { name -> onTrackArtist(t.copy(artist = name)) },
                onDismiss = { artistPickTrack = null },
            )
        }
        shareTrack?.let { t ->
            ShareSheet(trackId = t.youtubeVideoId ?: t.isrc, title = t.title, artist = t.artist, artUrl = t.albumArtUrl, onDismiss = { shareTrack = null })
        }
    }
}

@Composable
private fun FavoritesTopBar(
    onBack: () -> Unit,
    hasSongs: Boolean,
    onManage: () -> Unit,
    download: @Composable () -> Unit,
    middle: @Composable RowScope.() -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).pressScale(onClick = onBack), contentAlignment = Alignment.Center) {
            Icon(PhosphorIcons.Bold.ArrowLeft, "Back", tint = ink(0.85f), modifier = Modifier.size(22.dp))
        }
        middle()
        download()
        if (hasSongs) {
            Box(Modifier.size(40.dp).pressScale(onClick = onManage), contentAlignment = Alignment.Center) {
                Icon(PhosphorIcons.Bold.DotsThreeVertical, "Manage favorites", tint = ink(0.85f), modifier = Modifier.size(24.dp))
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
    }
}

@Composable
private fun EmptyFavorites(
    beat: Float,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(120.dp).border(1.dp, ink(0.06f), CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(92.dp).background(ink(0.07f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(
                    PhosphorIcons.Fill.Heart,
                    null,
                    tint = tint,
                    modifier = Modifier.size(38.dp).graphicsLayer { scaleX = beat; scaleY = beat },
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("No favorites yet", style = MaterialTheme.typography.headlineMedium, color = ink(), textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            "Tap the + on any song in Discover and it will show up here.",
            style = MaterialTheme.typography.bodyMedium,
            color = ink(0.6f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FavoritesList(
    songs: List<Track>,
    entries: List<ListEntry>,
    folds: AlbumFolds,
    downloadStates: Map<String, DownloadState>,
    nowPlayingIsrc: String?,
    accent: Color,
    beat: Float,
    subtitle: String,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onTrackMenu: (Track) -> Unit,
    onAlbumToggle: (ListEntry.Album) -> Unit,
    onAlbumMenu: (ListEntry.Album) -> Unit,
    onTrackArtist: (Track) -> Unit,
    onCancelDownload: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = 0)

    val firstRowFocus = remember { FocusRequester() }
    val live = LocalFocusLive.current
    val remoteInput = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val settled = LocalNavSettled.current
    LaunchedEffect(settled, live, remoteInput) {
        if (settled && live && remoteInput) runCatching { firstRowFocus.requestFocus() }
    }

    val threads = albumThreads(entries, folds, nowPlayingIsrc, accent)
    LazyColumn(
        state = listState,
        modifier = modifier.albumThreads(listState, threads, PageInset + FavoriteRailX, 10.dp + RowCover + 4.dp).elasticColumn(),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item(key = "hero") {
            Hero(
                songs = songs,
                subtitle = subtitle,
                beat = beat,
                tint = accent,
                onPlay = onPlay,
                onShuffle = onShuffle,
            )
        }
        item(key = "header") { SectionHeader("Songs") }
        val rowCount = entries.sumOf { e -> if (e is ListEntry.Album && folds.isOpen(e.id)) 1 + e.items.size else 1 }
        var rowPos = 0
        entries.forEach { entry ->
            when (entry) {
                is ListEntry.Single -> {
                    val song = entry.item.value
                    val pos = rowPos++
                    item(key = "${song.isrc}-${entry.item.index}") {
                        Box(Modifier.fillMaxWidth().then(gliding())) {
                            FavoriteRow(
                                song = song,
                                first = pos == 0,
                                last = pos == rowCount - 1,
                                playing = song.isrc == nowPlayingIsrc,
                                offline = downloadStates[song.isrc] == DownloadState.Done,
                                downloadState = downloadStates[song.isrc],
                                accent = accent,
                                focusRequester = if (pos == 0) firstRowFocus else null,
                                onClick = { onTrackClick(song) },
                                onLongClick = { onTrackMenu(song) },
                                onCancelDownload = { onCancelDownload(song) },
                                onArtist = { name -> onTrackArtist(song.copy(artist = name)) },
                            )
                        }
                    }
                }

                is ListEntry.Album -> {
                    val open = folds.isOpen(entry.id)
                    val headerPos = rowPos++
                    if (open) rowPos += entry.items.size
                    val holdsPlaying = nowPlayingIsrc != null && entry.holds(nowPlayingIsrc)
                    albumEntry(
                        album = entry,
                        expanded = open,
                        header = {
                            Box(Modifier.fillMaxWidth().then(gliding())) {
                                FavoriteAlbumHeader(
                                    album = entry,
                                    expanded = open,
                                    holdsPlaying = holdsPlaying,
                                    accent = accent,
                                    first = headerPos == 0,
                                    last = headerPos == rowCount - 1,
                                    focusRequester = if (headerPos == 0) firstRowFocus else null,
                                    onToggle = { onAlbumToggle(entry) },
                                    onLongClick = { onAlbumMenu(entry) },
                                    onMore = { onAlbumMenu(entry) },
                                )
                            }
                        },
                        child = { position, item ->
                            val song = item.value
                            val pos = headerPos + 1 + position
                            FavoriteAlbumChild(
                                album = entry,
                                position = position,
                                song = song,
                                playing = song.isrc == nowPlayingIsrc,
                                holdsPlaying = holdsPlaying,
                                accent = accent,
                                offline = downloadStates[song.isrc] == DownloadState.Done,
                                downloadState = downloadStates[song.isrc],
                                lastInAlbum = position == entry.items.lastIndex,
                                last = pos == rowCount - 1,
                                onClick = { onTrackClick(song) },
                                onLongClick = { onTrackMenu(song) },
                                onCancelDownload = { onCancelDownload(song) },
                                onArtist = { name -> onTrackArtist(song.copy(artist = name)) },
                            )
                        },
                    )
                }
            }
        }
        item(key = "footer") {
            Text(
                if (entries.any { it is ListEntry.Album }) {
                    "Tap an album to fold or unfold it. Press and hold a song or an album for more options."
                } else {
                    "Press and hold a song for more options. Reorder or remove songs from Manage."
                },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                color = ink(0.5f),
                modifier = Modifier.padding(horizontal = PageInset + 6.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun Hero(
    songs: List<Track>,
    subtitle: String,
    beat: Float,
    tint: Color,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    val palette = LocalCoverPalette.current
    Column(Modifier.fillMaxWidth().padding(horizontal = PageInset)) {
        Row(Modifier.padding(top = 4.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Favorites",
                style = MaterialTheme.typography.headlineLarge,
                color = ink(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                PhosphorIcons.Fill.Heart,
                null,
                tint = tint,
                modifier = Modifier.padding(start = 10.dp).size(24.dp).graphicsLayer { scaleX = beat; scaleY = beat },
            )
        }
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = ink(0.6f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp, start = 4.dp),
        )

        CoverMosaic(songs, Modifier.padding(top = 18.dp).align(Alignment.CenterHorizontally))

        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .pressScale(onClick = onPlay, focusCorner = 999.dp)
                    .clip(PillShape)
                    .background(ink(0.95f))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(PhosphorIcons.Fill.Play, null, tint = palette.base, modifier = Modifier.size(16.dp))
                Text(
                    "Play",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.base,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Row(
                Modifier
                    .pressScale(onClick = onShuffle)
                    .glass(PillShape)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(PhosphorIcons.Bold.Shuffle, null, tint = ink(), modifier = Modifier.size(16.dp))
                Text(
                    "Shuffle",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = ink(),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun CoverMosaic(
    songs: List<Track>,
    modifier: Modifier = Modifier,
) {
    val art = remember(songs) { songs.mapNotNull { it.albumArtUrl?.takeIf(String::isNotBlank) }.distinct().take(4) }
    val frame = RoundedCornerShape(26.dp)
    val inner = RoundedCornerShape(21.dp)
    Box(
        modifier
            .size(188.dp)
            .clip(frame)
            .background(Bezel)
            .border(1.dp, ink(0.14f), frame)
            .padding(5.dp)
            .clip(inner)
            .background(ink(0.07f)),
    ) {
        when {
            art.size >= 4 -> {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.weight(1f)) {
                        CoverImage(art[0], Modifier.weight(1f).fillMaxSize())
                        CoverImage(art[1], Modifier.weight(1f).fillMaxSize())
                    }
                    Row(Modifier.weight(1f)) {
                        CoverImage(art[2], Modifier.weight(1f).fillMaxSize())
                        CoverImage(art[3], Modifier.weight(1f).fillMaxSize())
                    }
                }
            }

            art.isNotEmpty() -> {
                CoverImage(art[0], Modifier.fillMaxSize())
            }

            else -> {
                Icon(
                    PhosphorIcons.Fill.Heart,
                    null,
                    tint = ink(0.35f),
                    modifier = Modifier.align(Alignment.Center).size(40.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = ink(0.85f),
        modifier = Modifier.padding(start = PageInset + 6.dp, end = PageInset, top = 14.dp, bottom = 8.dp),
    )
}

private fun blockShape(
    first: Boolean,
    last: Boolean,
): RoundedCornerShape {
    val top = if (first) BlockRadius else 0.dp
    val bottom = if (last) BlockRadius else 0.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteRow(
    song: Track,
    first: Boolean,
    last: Boolean,
    playing: Boolean,
    offline: Boolean,
    downloadState: DownloadState?,
    accent: Color,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCancelDownload: () -> Unit,
    onArtist: (String) -> Unit,
) {
    val shape = blockShape(first, last)
    val downloading = downloadState != null && downloadState != DownloadState.Done && downloadState !is DownloadState.Failed

    val scope = rememberCoroutineScope()
    val interaction = remember { PressPulseSource(scope, pressedScale = 0.982f) }
    val focused by interaction.collectIsFocusedAsState()
    val fill by animateColorAsState(
        if (playing) accent.copy(alpha = 0.14f) else ink(if (focused) 0.12f else 0.07f),
        tween(GamutMotion.CONTENT_MS),
        label = "rowFill",
    )

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PageInset)
            .graphicsLayer { scaleX = interaction.scale; scaleY = interaction.scale }
            .clip(shape)
            .background(fill)
            .then(if (focused) Modifier.border(2.dp, ink(0.9f), shape) else Modifier)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onKeyEvent { e ->
                if (e.key == Key.Menu && e.type == KeyEventType.KeyDown) {
                    onLongClick()
                    true
                } else {
                    false
                }
            }.combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BadgedCover(local = song.isLocal, tagSize = 20.dp) {
                TrackCover(song, RowCover, RowCoverShape)
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExplicitMark(song.isExplicit, ink(0.6f), size = 14.dp)
                    Text(
                        song.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (playing) accent else ink(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                ArtistLine(song.artist, song.album, onArtist, stackSize = 18.dp) { m ->
                    Text(
                        song.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ink(0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = m,
                    )
                }
                if (downloading && !playing) {
                    DownloadProgressLine(downloadState, Modifier.padding(top = 6.dp))
                }
            }
            when {
                downloading -> {
                    TrackDownloadButton(
                        downloadState,
                        onDownload = {},
                        onCancel = onCancelDownload,
                        onDone = {},
                        glyph = 20.dp,
                    )
                }

                playing -> {
                    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { NowPlayingBars(color = accent) }
                }

                else -> {
                    if (offline) {
                        Icon(PhosphorIcons.Fill.CheckCircle, "Available offline", tint = ink(0.5f), modifier = Modifier.size(16.dp))
                    }
                    if (song.durationMs > 0) {
                        Text(
                            formatClock(song.durationMs),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                            color = ink(0.5f),
                            maxLines = 1,
                            modifier = Modifier.padding(start = if (offline) 8.dp else 0.dp),
                        )
                    }
                }
            }
        }
        if (!last) {
            Box(
                Modifier
                    .padding(start = 12.dp + RowCover + 14.dp)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(ink(0.1f)),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteBlockRow(
    first: Boolean,
    last: Boolean,
    lit: Boolean,
    accent: Color,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = blockShape(first, last)
    val scope = rememberCoroutineScope()
    val interaction = remember { PressPulseSource(scope, pressedScale = 0.982f) }
    val focused by interaction.collectIsFocusedAsState()
    val fill by animateColorAsState(
        if (lit) accent.copy(alpha = 0.14f) else ink(if (focused) 0.12f else 0.07f),
        tween(GamutMotion.CONTENT_MS),
        label = "rowFill",
    )
    Box(Modifier.fillMaxWidth().padding(horizontal = PageInset)) {
        Column(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { scaleX = interaction.scale; scaleY = interaction.scale }
                .clip(shape)
                .background(fill)
                .then(if (focused) Modifier.border(2.dp, ink(0.9f), shape) else Modifier)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onKeyEvent { e ->
                    if (e.key == Key.Menu && e.type == KeyEventType.KeyDown) {
                        onLongClick()
                        true
                    } else {
                        false
                    }
                }.combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
            content = content,
        )
    }
}

private val FavoriteRailX = 12.dp + RowCover / 2

@Composable
private fun FavoriteAlbumHeader(
    album: ListEntry.Album,
    expanded: Boolean,
    holdsPlaying: Boolean,
    accent: Color,
    first: Boolean,
    last: Boolean,
    focusRequester: FocusRequester?,
    onToggle: () -> Unit,
    onLongClick: () -> Unit,
    onMore: () -> Unit,
) {
    FavoriteBlockRow(
        first = first,
        last = last,
        lit = holdsPlaying && !expanded,
        accent = accent,
        focusRequester = focusRequester,
        onClick = onToggle,
        onLongClick = onLongClick,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = if (expanded) 14.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumHeaderContent(
                album = album,
                expanded = expanded,
                playing = holdsPlaying && !expanded,
                accent = accent,
                cover = { CoverImage(album.coverUrl.orEmpty(), Modifier.size(RowCover).softCover(RowCoverShape)) },
                onMore = onMore,
            )
        }
        if (!expanded && !last) {
            Box(Modifier.padding(start = 12.dp + RowCover + 14.dp).fillMaxWidth().height(0.5.dp).background(ink(0.1f)))
        }
    }
}

@Composable
private fun FavoriteAlbumChild(
    album: ListEntry.Album,
    position: Int,
    song: Track,
    playing: Boolean,
    holdsPlaying: Boolean,
    accent: Color,
    offline: Boolean,
    downloadState: DownloadState?,
    lastInAlbum: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCancelDownload: () -> Unit,
    onArtist: (String) -> Unit,
) {
    val downloading = downloadState != null && downloadState != DownloadState.Done && downloadState !is DownloadState.Failed
    val contentStart = FavoriteRailX + RailChildInset
    FavoriteBlockRow(
        first = false,
        last = last,
        lit = playing,
        accent = accent,
        focusRequester = null,
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = contentStart, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumChildContent(
                number = position + 1,
                track = song,
                showArtist = showsArtistInAlbum(song, album),
                playing = playing,
                accent = accent,
                onArtist = onArtist,
                belowTitle = {
                    if (downloading && !playing) DownloadProgressLine(downloadState, Modifier.padding(top = 6.dp))
                },
                trailing = {
                    when {
                        downloading -> {
                            TrackDownloadButton(downloadState, onDownload = {}, onCancel = onCancelDownload, onDone = {}, glyph = 20.dp)
                        }

                        offline -> {
                            Icon(PhosphorIcons.Fill.CheckCircle, "Available offline", tint = ink(0.5f), modifier = Modifier.padding(start = 8.dp).size(16.dp))
                        }
                    }
                },
            )
        }
        if (!last) {
            Box(Modifier.padding(start = contentStart).fillMaxWidth().height(0.5.dp).background(ink(0.1f)))
        }
    }
}

private fun formatTotal(ms: Long): String {
    val minutes = (ms / 60_000).coerceAtLeast(1)
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "$h hr $m min" else "$m min"
}

private fun formatClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "$m:${s.toString().padStart(2, '0')}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackActionsSheet(
    track: Track,
    downloadState: DownloadState?,
    onDownload: () -> Unit,
    onRemoveDownload: () -> Unit,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onAddToPlaylist: (() -> Unit)?,
    onGoToArtist: () -> Unit,
    onRemove: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val notifier = LocalNotifier.current

    fun close(action: () -> Unit = {}) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            action()
        }
    }

    GamutSheet(onDismiss = onDismiss, sheetState = sheetState, scrollable = true) {
        Column(Modifier.sheetContent(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetHeader(
                title = track.title,
                subtitle = track.artist,
                eyebrow = if (track.isExplicit == true) "Explicit" else null,
                card = true,
                leading = {
                    BadgedCover(local = track.isLocal) {
                        TrackCover(track, 64.dp, SheetArtShape)
                    }
                },
            )
            SheetPrimaryButton("Play", { close(onPlay) }, icon = TablerIcons.Play)

            val downloadable = !track.isLocal && (downloadState == DownloadState.Done || downloadState == null || downloadState is DownloadState.Failed)
            if (downloadable || onAddToPlaylist != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (downloadable) {
                        val done = downloadState == DownloadState.Done
                        SheetPill(
                            icon = if (done) TablerIcons.CircleCheck else TablerIcons.CircleArrowDown,
                            label = if (done) "Remove download" else "Download",
                            onClick = { close(if (done) onRemoveDownload else onDownload) },
                            modifier = Modifier.weight(1f),
                            status = if (done) "Available offline" else null,
                        )
                    }
                    if (onAddToPlaylist != null) {
                        SheetPill(TablerIcons.Plus, "Add to playlist", { close(onAddToPlaylist) }, Modifier.weight(1f))
                    }
                }
            }
            SheetCard {
                SheetActionRow(
                    icon = TablerIcons.User,
                    label = if (splitArtists(track.artist).size > 1) "Go to artist\u2026" else "Go to artist",
                    onClick = { close(onGoToArtist) },
                )
                SheetCardDivider()
                SheetActionRow(TablerIcons.Share, "Share", { close(onShare) })
            }
            SheetCard {
                SheetActionRow(
                    icon = TablerIcons.Trash,
                    label = "Remove from favorites",
                    onClick = {
                        close {
                            onRemove()
                            notifier.success("Removed from favorites")
                        }
                    },
                    danger = true,
                )
            }
        }
    }
}

private const val VisibleSlots = 7
private val SideInset = 16.dp
private val PlayButtonSize = 44.dp

private val PlayMarkGap = 12.dp

private val SlotInset = 14.dp
private val CoverMargin = 32.dp

private const val WHEEL_VIDEO = 0.72f
private val WheelVideoCorner = 9.dp

private val WheelRadius = 400.dp

private const val WheelTilt = 0.55f

private const val FadeSlots = 3.7f

private val WheelDrift = 28.dp

private val LitPad = 8.dp
private val LitRingGap = 4.dp

@Composable
private fun FavoritesWheel(
    entries: List<ListEntry>,
    folds: AlbumFolds,
    downloadStates: Map<String, DownloadState>,
    nowPlayingIsrc: String?,
    accent: Color,
    onTrackClick: (Track) -> Unit,
    onTrackMenu: (Track) -> Unit,
    onAlbumToggle: (ListEntry.Album) -> Unit,
    onAlbumMenu: (ListEntry.Album) -> Unit,
    onTrackArtist: (Track) -> Unit,
    onCancelDownload: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val wheelItems = remember(entries, folds.open) { buildWheelItems(entries, folds) }
    val playingIndex = remember(wheelItems, nowPlayingIsrc) { wheelItems.indexOfFirst { it.plays(nowPlayingIsrc) } }
    val clickItem: (WheelItem) -> Unit = { item ->
        when (item) {
            is WheelItem.Song -> onTrackClick(item.track)
            is WheelItem.Child -> onTrackClick(item.track)
            is WheelItem.Header -> onAlbumToggle(item.album)
        }
    }
    val menuItem: (WheelItem) -> Unit = { item ->
        when (item) {
            is WheelItem.Song -> onTrackMenu(item.track)
            is WheelItem.Child -> onTrackMenu(item.track)
            is WheelItem.Header -> onAlbumMenu(item.album)
        }
    }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val trackColor = ink(0.14f)
    val pillColor = ink(0.06f)
    val litColor = ink(0.9f)
    val threads =
        wheelItems.withIndex().mapNotNull { (i, item) ->
            if (item is WheelItem.Header && item.open) {
                val last = i + item.album.items.size
                WheelThread(i, last, railColor(accent, nowPlayingIsrc != null && item.album.holds(nowPlayingIsrc)), hasNext = last < wheelItems.lastIndex)
            } else {
                null
            }
        }

    BoxWithConstraints(modifier) {
        val itemHeight = (maxHeight / VisibleSlots).coerceIn(64.dp, 104.dp)
        val pad = ((maxHeight - itemHeight) / 2).coerceAtLeast(0.dp)
        val rowWidth = (maxWidth - SideInset * 2 - WheelDrift).coerceIn(0.dp, 520.dp)
        val rowStart = (maxWidth - rowWidth) / 2
        val coverSize = itemHeight - CoverMargin
        val ringX = rowStart + SlotInset + coverSize / 2
        val start = if (playingIndex >= 0) playingIndex else 0
        val state = rememberLazyListState(initialFirstVisibleItemIndex = start)

        val wheelFocus = remember { FocusRequester() }
        var wheelFocused by remember { mutableStateOf(false) }
        var target by remember { mutableIntStateOf(start.coerceIn(0, wheelItems.lastIndex)) }
        var enterLong by remember { mutableStateOf(false) }
        val live = LocalFocusLive.current
        val remoteInput = LocalInputModeManager.current.inputMode == InputMode.Keyboard
        val settled = LocalNavSettled.current

        LaunchedEffect(state) {
            snapshotFlow { state.centerKey() to state.isScrollInProgress }
                .collect { (key, moving) -> if (!moving && key != null) target = key }
        }
        LaunchedEffect(settled, live, remoteInput) {
            if (settled && live && remoteInput) runCatching { wheelFocus.requestFocus() }
        }
        LaunchedEffect(state) {
            snapshotFlow { state.centerKey() }
                .distinctUntilChanged()
                .drop(1)
                .collect { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        }

        val activeIndex by remember {
            derivedStateOf { if (state.isScrollInProgress) -1 else state.centerKey() ?: -1 }
        }
        val litStrength by animateFloatAsState(if (activeIndex >= 0) 1f else 0.55f, label = "wheelLit")
        val litIsChild by remember(wheelItems) { derivedStateOf { wheelItems.getOrNull(state.centerKey() ?: -1) is WheelItem.Child } }
        val ringStrength by animateFloatAsState(if (litIsChild) 0f else litStrength, label = "wheelRing")
        val songMix by animateFloatAsState(if (litIsChild) 1f else 0f, label = "wheelPill")
        val litIsVideo by remember(wheelItems) {
            derivedStateOf { (wheelItems.getOrNull(state.centerKey() ?: -1) as? WheelItem.Song)?.track?.isVideo == true }
        }
        val videoMix by animateFloatAsState(if (litIsVideo) 1f else 0f, GamutMotion.snap, label = "wheelFrame")

        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            val r = WheelRadius.toPx()
            val cover = coverSize.toPx()
            val litX = ringX.toPx()
            val midY = size.height / 2f
            val c = Offset(litX + r, midY)

            drawCircle(trackColor, radius = r, center = c, style = Stroke(width = 1.dp.toPx()))

            val padPx = LitPad.toPx()
            val squareness = videoMix.coerceIn(0f, 1f)
            val artHeight = lerp(cover, cover * WHEEL_VIDEO, videoMix)
            val artWidth = lerp(cover, cover * WHEEL_VIDEO * VideoStill.ASPECT, videoMix)
            val coverLeft = litX - artWidth / 2f - padPx
            val coverHeight = artHeight + padPx * 2f
            val songLeft = litX + cover / 2f
            val songHeight = coverHeight * 0.8f
            val pillLeft = coverLeft + (songLeft - coverLeft) * songMix
            val pillHeight = coverHeight + (songHeight - coverHeight) * songMix
            drawRoundRect(
                color = pillColor.copy(alpha = pillColor.alpha * litStrength),
                topLeft = Offset(pillLeft, midY - pillHeight / 2f),
                size = Size((rowStart + rowWidth).toPx() - pillLeft, pillHeight),
                cornerRadius = CornerRadius(lerp(pillHeight / 2f, WheelVideoCorner.toPx() + padPx, squareness * (1f - songMix))),
            )
            val gap = LitRingGap.toPx()
            val ring = Size(artWidth + gap * 2f, artHeight + gap * 2f)
            drawRoundRect(
                color = litColor.copy(alpha = litColor.alpha * ringStrength),
                topLeft = Offset(litX - ring.width / 2f, midY - ring.height / 2f),
                size = ring,
                cornerRadius = CornerRadius(lerp(ring.height / 2f, WheelVideoCorner.toPx() + gap, squareness)),
                style = Stroke(width = (if (wheelFocused) 2.5.dp else 1.5.dp).toPx()),
            )
            drawWheelThreads(
                state = state,
                threads = threads,
                center = c,
                radius = r,
                slot = itemHeight.toPx(),
                cover = cover,
            )
            drawRect(
                brush =
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.16f to Color.Black,
                        0.84f to Color.Black,
                        1f to Color.Transparent,
                    ),
                blendMode = BlendMode.DstIn,
            )
        }

        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .focusProperties { if (!live) canFocus = false }
                    .focusRequester(wheelFocus)
                    .onFocusChanged { wheelFocused = it.isFocused }
                    .onKeyEvent { e ->
                        val last = wheelItems.lastIndex
                        when (e.key) {
                            Key.DirectionDown, Key.DirectionUp -> {
                                val next = target + if (e.key == Key.DirectionDown) 1 else -1
                                if (next !in 0..last) {
                                    false
                                } else {
                                    if (e.type == KeyEventType.KeyDown) {
                                        target = next
                                        scope.launch { state.animateScrollToItem(next) }
                                    }
                                    true
                                }
                            }

                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                                if (e.type == KeyEventType.KeyDown) {
                                    if (e.nativeKeyEvent.isLongPress) {
                                        enterLong = true
                                        wheelItems.getOrNull(target)?.let(menuItem)
                                    }
                                } else if (e.type == KeyEventType.KeyUp) {
                                    if (!enterLong) wheelItems.getOrNull(target)?.let(clickItem)
                                    enterLong = false
                                }
                                true
                            }

                            Key.Menu -> {
                                if (e.type == KeyEventType.KeyDown) wheelItems.getOrNull(target)?.let(menuItem)
                                true
                            }

                            else -> {
                                false
                            }
                        }
                    }.focusable(),
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            contentPadding = PaddingValues(vertical = pad),
        ) {
            items(count = wheelItems.size, key = { it }) { index ->
                when (val item = wheelItems[index]) {
                    is WheelItem.Song -> {
                        val song = item.track
                        WheelRow(
                            song = song,
                            index = index,
                            itemHeight = itemHeight,
                            rowWidth = rowWidth,
                            rowStart = rowStart,
                            state = state,
                            active = index == activeIndex,
                            offline = downloadStates[song.isrc] == DownloadState.Done,
                            downloadState = downloadStates[song.isrc],
                            playing = index == playingIndex,
                            accent = accent,
                            onClick = { onTrackClick(song) },
                            onLongClick = { onTrackMenu(song) },
                            onCancelDownload = { onCancelDownload(song) },
                            onArtist = { name -> onTrackArtist(song.copy(artist = name)) },
                        )
                    }

                    is WheelItem.Header -> {
                        WheelAlbumHeaderRow(
                            album = item.album,
                            open = item.open,
                            lit = index == playingIndex,
                            index = index,
                            itemHeight = itemHeight,
                            rowWidth = rowWidth,
                            rowStart = rowStart,
                            state = state,
                            active = index == activeIndex,
                            accent = accent,
                            onClick = { onAlbumToggle(item.album) },
                            onLongClick = { onAlbumMenu(item.album) },
                        )
                    }

                    is WheelItem.Child -> {
                        val song = item.track
                        WheelAlbumChildRow(
                            album = item.album,
                            position = item.position,
                            song = song,
                            playing = index == playingIndex,
                            offline = downloadStates[song.isrc] == DownloadState.Done,
                            downloadState = downloadStates[song.isrc],
                            index = index,
                            itemHeight = itemHeight,
                            rowWidth = rowWidth,
                            rowStart = rowStart,
                            state = state,
                            active = index == activeIndex,
                            accent = accent,
                            onClick = { onTrackClick(song) },
                            onLongClick = { onTrackMenu(song) },
                            onCancelDownload = { onCancelDownload(song) },
                            onArtist = { name -> onTrackArtist(song.copy(artist = name)) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WheelRow(
    song: Track,
    index: Int,
    itemHeight: Dp,
    rowWidth: Dp,
    rowStart: Dp,
    state: LazyListState,
    active: Boolean,
    offline: Boolean,
    downloadState: DownloadState?,
    playing: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCancelDownload: () -> Unit,
    onArtist: (String) -> Unit,
) {
    val coverSize = itemHeight - CoverMargin
    val downloading = downloadState != null && downloadState != DownloadState.Done && downloadState !is DownloadState.Failed

    WheelSlot(
        index = index,
        itemHeight = itemHeight,
        rowWidth = rowWidth,
        rowStart = rowStart,
        state = state,
        active = active,
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
        BadgedCover(local = song.isLocal, tagSize = 22.dp) {
            WheelCover(song, coverSize)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExplicitMark(song.isExplicit, ink(0.6f), size = 14.dp)
                Text(
                    song.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (playing) accent else ink(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (offline) {
                    Icon(
                        PhosphorIcons.Fill.CheckCircle,
                        "Available offline",
                        tint = ink(0.5f),
                        modifier = Modifier.padding(start = 6.dp).size(13.dp),
                    )
                }
            }
            ArtistLine(song.artist, song.album, onArtist, stackSize = 18.dp) { m ->
                Text(
                    song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ink(0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = m,
                )
            }
            if (downloading && !playing) {
                DownloadProgressLine(downloadState, Modifier.padding(top = 5.dp))
            }
        }
        if (downloading) {
            TrackDownloadButton(
                downloadState,
                onDownload = {},
                onCancel = { if (active) onCancelDownload() },
                onDone = {},
                glyph = 20.dp,
            )
        }
        Spacer(Modifier.width(PlayMarkGap))
        WheelPlayMark(playing = playing, accent = accent, state = state, index = index)
    }
}

private sealed interface WheelItem {
    data class Song(
        val track: Track,
    ) : WheelItem

    data class Header(
        val album: ListEntry.Album,
        val open: Boolean,
    ) : WheelItem

    data class Child(
        val album: ListEntry.Album,
        val position: Int,
        val track: Track,
    ) : WheelItem
}

private fun buildWheelItems(
    entries: List<ListEntry>,
    folds: AlbumFolds,
): List<WheelItem> =
    buildList {
        for (entry in entries) {
            when (entry) {
                is ListEntry.Single -> {
                    add(WheelItem.Song(entry.item.value))
                }

                is ListEntry.Album -> {
                    val open = folds.isOpen(entry.id)
                    add(WheelItem.Header(entry, open))
                    if (open) entry.items.forEachIndexed { position, item -> add(WheelItem.Child(entry, position, item.value)) }
                }
            }
        }
    }

private fun WheelItem.plays(isrc: String?): Boolean =
    isrc != null &&
        when (this) {
            is WheelItem.Song -> track.isrc == isrc
            is WheelItem.Child -> track.isrc == isrc
            is WheelItem.Header -> !open && album.holds(isrc)
        }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WheelSlot(
    index: Int,
    itemHeight: Dp,
    rowWidth: Dp,
    rowStart: Dp,
    state: LazyListState,
    active: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pulsed by interaction.collectIsPulsedAsState()
    val pressScale by animateFloatAsState(if (pulsed && active) 0.96f else 1f, GamutMotion.press(pulsed), label = "wheelRowPress")
    val coverMiddle = rowStart + SlotInset + (itemHeight - CoverMargin) / 2

    Box(
        Modifier
            .fillMaxWidth()
            .height(itemHeight)
            .wheelTransform(state, index, coverMiddle)
            .focusProperties { canFocus = false },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .width(rowWidth)
                .height(itemHeight)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .then(
                    if (active) {
                        Modifier.combinedClickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = onClick,
                            onLongClick = onLongClick,
                        )
                    } else {
                        Modifier
                    },
                ).padding(horizontal = SlotInset),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun WheelCover(
    song: Track,
    size: Dp,
) {
    if (!song.isVideo) {
        TrackCover(song, size, CircleShape)
        return
    }
    val height = size * WHEEL_VIDEO
    val width = height * VideoStill.ASPECT
    CoverImage(
        remember(song.albumArtUrl) { resolveCoverUrl(song.albumArtUrl, 200) },
        Modifier
            .layout { measurable, _ ->
                val placeable = measurable.measure(Constraints.fixed(width.roundToPx(), height.roundToPx()))
                val over = (placeable.width - size.roundToPx()) / 2
                layout(placeable.width - over, placeable.height) { placeable.place(-over, 0) }
            }.softCover(RoundedCornerShape(WheelVideoCorner)),
    )
}

@Composable
private fun WheelPlayMark(
    playing: Boolean,
    accent: Color,
    state: LazyListState,
    index: Int,
) {
    Box(
        Modifier
            .size(PlayButtonSize)
            .graphicsLayer { alpha = ((state.focusOf(index) - 0.5f) * 2f).coerceIn(0f, 1f) }
            .clip(CircleShape)
            .background(if (playing) accent.copy(alpha = 0.18f) else ink(0.95f)),
        contentAlignment = Alignment.Center,
    ) {
        if (playing) {
            NowPlayingBars(color = accent)
        } else {
            Icon(PhosphorIcons.Fill.Play, "Play", tint = LocalCoverPalette.current.base, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun WheelAlbumHeaderRow(
    album: ListEntry.Album,
    open: Boolean,
    lit: Boolean,
    index: Int,
    itemHeight: Dp,
    rowWidth: Dp,
    rowStart: Dp,
    state: LazyListState,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val coverSize = itemHeight - CoverMargin
    WheelSlot(
        index = index,
        itemHeight = itemHeight,
        rowWidth = rowWidth,
        rowStart = rowStart,
        state = state,
        active = active,
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
        AlbumHeaderContent(
            album = album,
            expanded = open,
            playing = lit,
            accent = accent,
            cover = { CoverImage(album.coverUrl.orEmpty(), Modifier.size(coverSize).softCover(CircleShape)) },
            onMore = null,
        )
    }
}

@Composable
private fun WheelAlbumChildRow(
    album: ListEntry.Album,
    position: Int,
    song: Track,
    playing: Boolean,
    offline: Boolean,
    downloadState: DownloadState?,
    index: Int,
    itemHeight: Dp,
    rowWidth: Dp,
    rowStart: Dp,
    state: LazyListState,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCancelDownload: () -> Unit,
    onArtist: (String) -> Unit,
) {
    val coverSize = itemHeight - CoverMargin
    val downloading = downloadState != null && downloadState != DownloadState.Done && downloadState !is DownloadState.Failed
    WheelSlot(
        index = index,
        itemHeight = itemHeight,
        rowWidth = rowWidth,
        rowStart = rowStart,
        state = state,
        active = active,
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
        Spacer(Modifier.width(coverSize + 14.dp))
        AlbumChildContent(
            number = position + 1,
            track = song,
            showArtist = showsArtistInAlbum(song, album),
            playing = playing,
            accent = accent,
            onArtist = onArtist,
            belowTitle = {
                if (downloading && !playing) DownloadProgressLine(downloadState, Modifier.padding(top = 5.dp))
            },
            titleStyle = MaterialTheme.typography.titleMedium,
            trailing = {
                if (downloading) {
                    TrackDownloadButton(downloadState, onDownload = {}, onCancel = { if (active) onCancelDownload() }, onDone = {}, glyph = 20.dp)
                } else if (offline) {
                    Icon(PhosphorIcons.Fill.CheckCircle, "Available offline", tint = ink(0.5f), modifier = Modifier.padding(start = 6.dp).size(13.dp))
                }
            },
        )
        Spacer(Modifier.width(PlayMarkGap))
        WheelPlayMark(playing = playing, accent = accent, state = state, index = index)
    }
}

private class WheelThread(
    val header: Int,
    val last: Int,
    val color: Color,
    val hasNext: Boolean,
)

private fun DrawScope.drawWheelThreads(
    state: LazyListState,
    threads: List<WheelThread>,
    center: Offset,
    radius: Float,
    slot: Float,
    cover: Float,
) {
    if (threads.isEmpty()) return
    val info = state.layoutInfo
    val ref = info.visibleItemsInfo.firstOrNull() ?: return
    val lit = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    val refDistance = (ref.offset + ref.size / 2f - lit) / ref.size
    fun angleOf(i: Int) = (refDistance + (i - ref.index)) * slot / radius

    fun deg(theta: Float) = 180f - Math.toDegrees(theta.toDouble()).toFloat()

    val limit = 0.9f
    val rect = Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius)

    val fadeSteps = (-8..8).map { it * 0.5f }
    val yAt = fadeSteps.map { center.y + radius * sin(it * slot / radius) }
    val top = yAt.first()
    val span = (yAt.last() - top).coerceAtLeast(1f)

    threads.forEach { thread ->
        val startTheta = angleOf(thread.header)
        val endTheta = angleOf(thread.last) + (if (thread.hasNext) slot - cover / 2f else slot / 2f) / radius
        if (endTheta < -limit || startTheta > limit) return@forEach
        val from = startTheta.coerceIn(-limit, limit)
        val to = endTheta.coerceIn(-limit, limit)
        val path = Path()
        path.arcTo(rect, deg(from), deg(to) - deg(from), true)
        val stops =
            Array(fadeSteps.size) { n ->
                val strength = (1f - abs(fadeSteps[n]) / FadeSlots).coerceIn(0f, 1f).pow(0.9f)
                ((yAt[n] - top) / span) to thread.color.copy(alpha = thread.color.alpha * strength)
            }
        val brush = Brush.verticalGradient(*stops, startY = top, endY = yAt.last())
        drawPath(path, brush, style = Stroke(width = RailWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun LazyListState.centerKey(): Int? {
    val info = layoutInfo
    val c = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    return info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2f - c) }?.key as? Int
}

private fun LazyListState.distanceFromCenter(key: Int): Float? {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
    val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    return (item.offset + item.size / 2f - center) / item.size
}

private fun LazyListState.focusOf(key: Int): Float = (1f - abs(distanceFromCenter(key) ?: 9f)).coerceIn(0f, 1f)

private fun Modifier.wheelTransform(
    state: LazyListState,
    key: Int,
    pivotX: Dp,
): Modifier =
    graphicsLayer {
        val d = state.distanceFromCenter(key) ?: return@graphicsLayer
        val y = d * size.height
        val r = WheelRadius.toPx()
        val phi = (y / r).coerceIn(-0.9f, 0.9f)
        val scale = (1f - 0.06f * abs(d)).coerceAtLeast(0.72f)
        translationX = r * (1f - cos(phi))
        translationY = r * sin(phi) - y
        rotationZ = -Math.toDegrees((phi * WheelTilt).toDouble()).toFloat()
        scaleX = scale
        scaleY = scale
        transformOrigin = TransformOrigin(pivotX.toPx() / size.width.coerceAtLeast(1f), 0.5f)
        alpha = (1f - abs(d) / FadeSlots).coerceIn(0f, 1f).pow(0.9f)
    }
