package com.gamut.feature.library

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import com.gamut.core.designsystem.ExplicitMark
import com.gamut.core.designsystem.SheetActionRow
import com.gamut.core.designsystem.SheetArtShape
import com.gamut.core.designsystem.SheetCard
import com.gamut.core.designsystem.SheetCardDivider
import com.gamut.core.designsystem.SheetCover
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.SheetPill
import com.gamut.core.designsystem.SheetPrimaryButton
import com.gamut.core.designsystem.SheetSectionLabel
import com.gamut.core.designsystem.SheetTile
import com.gamut.core.designsystem.sheetContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.bold.ArrowCircleDown
import com.adamglin.phosphoricons.bold.ArrowLeft
import com.adamglin.phosphoricons.bold.BoxArrowDown
import com.adamglin.phosphoricons.bold.DotsThreeVertical
import com.adamglin.phosphoricons.bold.MagnifyingGlass
import com.adamglin.phosphoricons.bold.Shuffle
import com.adamglin.phosphoricons.bold.VinylRecord
import com.adamglin.phosphoricons.bold.X
import com.adamglin.phosphoricons.fill.Archive
import com.adamglin.phosphoricons.fill.CheckCircle
import com.adamglin.phosphoricons.fill.Play
import com.gamut.core.designsystem.ArtistLine
import com.gamut.core.designsystem.ArtistPickerSheet
import com.gamut.core.designsystem.CoverTheme
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.LocalNavSettled
import com.gamut.core.designsystem.NowPlayingBars
import com.gamut.core.designsystem.PlaylistStyle
import com.gamut.core.designsystem.ShareSheet
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.TransparentStatusBar
import com.gamut.core.designsystem.collectIsPulsedAsState
import com.gamut.core.designsystem.focusRing
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.isWideLayout
import com.gamut.core.designsystem.pressScale
import com.gamut.core.designsystem.rememberArtistTap
import com.gamut.core.designsystem.splitArtists
import com.gamut.core.designsystem.thumbnailBorder
import com.gamut.core.model.Track
import com.gamut.feature.resolver.DownloadState
import com.gamut.feature.resolver.formatSpeed
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.gamut.core.designsystem.WideHero
import com.gamut.core.designsystem.WideHeroTitle
import com.gamut.core.designsystem.HeroPillButton
import com.gamut.core.designsystem.wideEdgeMargin
import com.gamut.core.designsystem.onMenuKey
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

private val HeaderCoverShape = RoundedCornerShape(20.dp)
private val PillShape = RoundedCornerShape(50)
private val PanelShape = RoundedCornerShape(16.dp)
private val DangerColor = Color(0xFFFF6B6B)
private const val MAX_NAME_LENGTH = 60

@Composable
private fun sheetInk(alpha: Float = 1f): Color = ink(alpha)

private enum class PlaylistSheet { None, Options, Edit }

private typealias Listed = IndexedValue<Track>

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistScreen(
    playlistId: String,
    title: String = "Playlist",
    onBack: () -> Unit,
    onPlay: (List<Track>) -> Unit = {},
    onShuffle: (List<Track>) -> Unit = {},
    onTrackSelected: (Track) -> Unit = {},
    onAddSongs: () -> Unit = {},
    nowPlayingIsrc: String? = null,
    favoriteIsrcs: Set<String> = emptySet(),
    existingLocalIsrcs: Set<String>? = null,
    onToggleFavorite: (Track) -> Unit = {},
    onTrackArtist: (Track) -> Unit = {},
    viewModel: PlaylistViewModel = viewModel(),
    downloads: PlaylistDownloadsViewModel = viewModel(),
    nowPlaying: @Composable () -> Unit = {},
    style: PlaylistStyle = PlaylistStyle.Classic,
    importSummary: ImportSummaryUi? = null,
    onDismissImportSummary: () -> Unit = {},
) {
    val storedRows by viewModel.rows.collectAsStateWithLifecycle()
    val rows =
        remember(storedRows, existingLocalIsrcs) {
            if (existingLocalIsrcs == null) storedRows else storedRows.filter { !it.track.isLocal || it.track.isrc in existingLocalIsrcs }
        }
    val songs = remember(rows) { rows.map { it.track } }
    LaunchedEffect(storedRows, existingLocalIsrcs) {
        if (rows.size != storedRows.size) viewModel.setTracks(songs)
    }
    val folds = rememberAlbumFolds()
    var albumMenuId by remember { mutableStateOf<String?>(null) }
    val playlist by viewModel.playlist.collectAsStateWithLifecycle()
    val downloadStates by downloads.states.collectAsStateWithLifecycle()
    val palette = LocalCoverPalette.current
    val haptic = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val immersive = style == PlaylistStyle.Immersive
    val listState = rememberLazyListState()
    val coverBehindStatusBar = immersive && songs.isNotEmpty() && listState.firstVisibleItemIndex == 0
    TransparentStatusBar(darkIcons = palette.isLight && !coverBehindStatusBar)
    val settled = LocalNavSettled.current

    val name = playlist?.name ?: title
    var sheet by remember { mutableStateOf(PlaylistSheet.None) }
    var showManage by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmRemoveDownloads by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }
    var draftCover by remember { mutableStateOf<String?>(null) }
    val draftTags = remember { mutableStateListOf<String>() }
    var menuIndex by remember { mutableStateOf<Int?>(null) }
    var shareTrack by remember { mutableStateOf<Track?>(null) }
    var artistPickTrack by remember { mutableStateOf<Track?>(null) }
    var query by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val searching = query.isNotBlank()
    var offlineOnly by rememberSaveable { mutableStateOf(false) }
    val filtering = searching || offlineOnly

    val streamed = remember(songs) { songs.filter { !it.isLocal } }
    val streamedIsrcs = remember(streamed) { streamed.map { it.isrc }.distinct() }
    val states =
        remember(downloadStates, songs) {
            downloadStates + songs.filter { it.isLocal }.associate { it.isrc to DownloadState.Done }
        }
    val isrcs = remember(songs) { songs.map { it.isrc }.distinct() }
    val downloadUi = remember(isrcs, states) { playlistDownloadUi(isrcs, states) }
    val downloadedCount = remember(isrcs, states) { isrcs.count { states[it] == DownloadState.Done } }
    val streamedDownloaded = remember(streamedIsrcs, downloadStates) { streamedIsrcs.count { downloadStates[it] == DownloadState.Done } }

    val visible: List<Listed> =
        remember(songs, query, offlineOnly, states) {
            val q = query.trim().lowercase()
            songs.withIndex().filter { (_, t) ->
                (!offlineOnly || states[t.isrc] == DownloadState.Done) &&
                    (
                        q.isEmpty() || t.title.lowercase().contains(q) || t.artist.lowercase().contains(q) ||
                            t.album
                                .orEmpty()
                                .lowercase()
                                .contains(q)
                    )
            }
        }

    val groupedEntries = remember(rows) { buildEntries(rows) }

    val customCover = playlist?.coverUri
    val coverUrl = customCover ?: songs.lastOrNull()?.albumArtUrl
    val playingCover =
        remember(songs, nowPlayingIsrc) {
            nowPlayingIsrc?.let { id -> songs.firstOrNull { it.isrc == id }?.albumArtUrl?.takeIf { it.isNotBlank() } }
        }
    val vinylCoverUrl = playingCover ?: coverUrl

    val pickDraftCover = rememberCoverPicker { draftCover = it }
    val pickQuickCover = rememberCoverPicker { uri -> playlist?.let { viewModel.save(it.name, it.tags, uri, null) } }

    fun startEdit() {
        draftName = name
        draftCover = playlist?.coverUri
        draftTags.clear()
        draftTags.addAll(playlist?.tags.orEmpty())
        sheet = PlaylistSheet.Edit
    }

    fun saveEdit() {
        if (draftName.isBlank()) return
        viewModel.save(draftName, draftTags.toList(), draftCover, null)
        sheet = PlaylistSheet.None
    }

    fun closeSheet(
        state: SheetState,
        then: () -> Unit = {},
    ) {
        scope.launch { state.hide() }.invokeOnCompletion {
            sheet = PlaylistSheet.None
            then()
        }
    }

    val onDownloadClick: () -> Unit = {
        when (downloadUi.status) {
            PlaylistDownloadStatus.Idle -> downloads.download(streamed, label = name)
            PlaylistDownloadStatus.Active -> downloads.cancel(streamedIsrcs)
            PlaylistDownloadStatus.Done -> if (streamedIsrcs.isNotEmpty()) confirmRemoveDownloads = true
        }
    }

    BackHandler(enabled = searchOpen || searching || offlineOnly) {
        query = ""
        searchOpen = false
        offlineOnly = false
        focus.clearFocus()
    }
    LaunchedEffect(searchOpen) {
        if (searchOpen) runCatching { searchFocus.requestFocus() }
    }

    CoverTheme(palette) {
        val accent = MaterialTheme.colorScheme.primary
        val wide = isWideLayout()
        BoxWithConstraints(Modifier.fillMaxSize()) {
        val artHeight = maxWidth
        val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + TopBarHeight
        val showArt = immersive && !wide && songs.isNotEmpty() && !vinylCoverUrl.isNullOrBlank()
        if (showArt && !filtering) ImmersiveBackdrop(vinylCoverUrl.orEmpty(), artHeight, listState)
        Column(Modifier.fillMaxSize().statusBarsPadding().then(if (searchFocused) Modifier.imePadding() else Modifier)) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                TopIcon(PhosphorIcons.Bold.ArrowLeft, "Back", onArt = showArt, onClick = onBack)
                if (searchOpen) {
                    SearchField(
                        query = query,
                        onChange = { query = it },
                        onFocus = { searchFocused = it },
                        onDone = { focus.clearFocus() },
                        focusRequester = searchFocus,
                        onArt = showArt,
                        modifier = Modifier.weight(1f).padding(start = 4.dp, end = 4.dp),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (songs.isNotEmpty()) {
                    OfflineChip(active = offlineOnly, compact = searchOpen, onArt = showArt) { offlineOnly = !offlineOnly }
                    Spacer(Modifier.width(4.dp))
                }
                if (songs.isNotEmpty() || searchOpen) {
                    if (searchOpen) {
                        TopIcon(PhosphorIcons.Bold.X, "Close search", onArt = showArt) {
                            query = ""
                            searchOpen = false
                            focus.clearFocus()
                        }
                    } else {
                        TopIcon(PhosphorIcons.Bold.MagnifyingGlass, "Search", onArt = showArt) { searchOpen = true }
                    }
                }
            }
            val vinyl = style == PlaylistStyle.Vinyl
            val headerStatus =
                when (downloadUi.status) {
                    PlaylistDownloadStatus.Active ->
                        buildString {
                            append("Downloading ${minOf(downloadUi.done + 1, downloadUi.total)} of ${downloadUi.total}")
                            if (downloadUi.bytesPerSec > 0) append(" \u00B7 ${formatSpeed(downloadUi.bytesPerSec)}")
                        }

                    PlaylistDownloadStatus.Done -> null

                    PlaylistDownloadStatus.Idle ->
                        when {
                            downloadUi.failed > 0 -> "${downloadUi.failed} couldn\u2019t download \u00B7 tap to retry"
                            downloadedCount > 0 -> "$downloadedCount of ${isrcs.size} downloaded"
                            else -> null
                        }
                }
            val artistCount = songs.flatMap { splitArtists(it.artist) }.distinctBy { it.lowercase() }.size
            val headerSlot: @Composable () -> Unit = {
                if (wide) {
                    WidePlaylistHero(
                        title = name,
                        coverUrl = if (vinyl) vinylCoverUrl else coverUrl,
                        round = vinyl,
                        tags = playlist?.tags.orEmpty(),
                        songCount = songs.size,
                        artistCount = artistCount,
                        statusLine = headerStatus,
                        downloadUi = downloadUi,
                        offline = downloadUi.status == PlaylistDownloadStatus.Done,
                        onDownload = onDownloadClick,
                        onMore = if (playlist != null) ({ sheet = PlaylistSheet.Options }) else null,
                        onPlay = { onPlay(songs) },
                        onShuffle = { onShuffle(songs) },
                    )
                } else if (vinyl) {
                    VinylHeader(
                        title = name,
                        coverUrl = vinylCoverUrl,
                        tags = playlist?.tags.orEmpty(),
                        songCount = songs.size,
                        artistCount = artistCount,
                        totalMs = songs.sumOf { it.durationMs.toLong() },
                        statusLine = headerStatus,
                        downloadUi = downloadUi,
                        offline = downloadUi.status == PlaylistDownloadStatus.Done,
                        spinning = nowPlayingIsrc != null && songs.any { it.isrc == nowPlayingIsrc },
                        onDownload = onDownloadClick,
                        onMore = if (playlist != null) ({ sheet = PlaylistSheet.Options }) else null,
                        onPlay = { onPlay(songs) },
                        onShuffle = { onShuffle(songs) },
                    )
                } else if (immersive && !wide) {
                    ImmersiveHeader(
                        title = name,
                        hasArt = showArt,
                        artSpace = (artHeight - topInset - ImmersiveOverlap).coerceAtLeast(0.dp),
                        tags = playlist?.tags.orEmpty(),
                        songCount = songs.size,
                        artistCount = artistCount,
                        totalMs = songs.sumOf { it.durationMs.toLong() },
                        statusLine = headerStatus,
                        downloadUi = downloadUi,
                        offline = downloadUi.status == PlaylistDownloadStatus.Done,
                        onDownload = onDownloadClick,
                        onMore = if (playlist != null) ({ sheet = PlaylistSheet.Options }) else null,
                        onPlay = { onPlay(songs) },
                        onShuffle = { onShuffle(songs) },
                    )
                } else {
                    PlaylistHeader(
                        title = name,
                        coverUrl = coverUrl,
                        tags = playlist?.tags.orEmpty(),
                        songCount = songs.size,
                        artistCount = artistCount,
                        statusLine = headerStatus,
                        downloadUi = downloadUi,
                        offline = downloadUi.status == PlaylistDownloadStatus.Done,
                        onDownload = onDownloadClick,
                        onMore = if (playlist != null) ({ sheet = PlaylistSheet.Options }) else null,
                        onPlay = { onPlay(songs) },
                        onShuffle = { onShuffle(songs) },
                    )
                }
            }
            val actionsFor: (Listed) -> SongActions = { item ->
                val song = item.value
                SongActions(
                    downloadState = states[song.isrc],
                    onDownload = { downloads.download(listOf(song)) },
                    onCancelDownload = { downloads.cancel(listOf(song.isrc)) },
                    onArtist = { artist -> onTrackArtist(song.copy(artist = artist)) },
                    onClick = { onTrackSelected(song) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuIndex = item.index
                    },
                    onMore = { menuIndex = item.index },
                )
            }
            val openAlbumMenu: (ListEntry.Album) -> Unit = { album ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                albumMenuId = album.id
            }
            val toggleAlbum: (ListEntry.Album) -> Unit = { album ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                folds.toggle(album.id)
            }

            val singleRow: @Composable (Listed, Int, Boolean) -> Unit = { item, pos, last ->
                val song = item.value
                val a = actionsFor(item)
                if (vinyl) {
                    VinylTrackRow(
                        label = (item.index + 1).toString(),
                        first = pos == 0,
                        last = last,
                        track = song,
                        isPlaying = song.isrc == nowPlayingIsrc,
                        accent = accent,
                        downloadState = a.downloadState,
                        onDownload = a.onDownload,
                        onCancelDownload = a.onCancelDownload,
                        onArtist = a.onArtist,
                        onClick = a.onClick,
                        onLongClick = a.onLongClick,
                        onMore = a.onMore,
                    )
                } else if (immersive) {
                    ImmersiveTrackRow(
                        last = last,
                        track = song,
                        isPlaying = song.isrc == nowPlayingIsrc,
                        accent = accent,
                        downloadState = a.downloadState,
                        onDownload = a.onDownload,
                        onCancelDownload = a.onCancelDownload,
                        onArtist = a.onArtist,
                        onClick = a.onClick,
                        onLongClick = a.onLongClick,
                        onMore = a.onMore,
                    )
                } else {
                    PlaylistTrackRow(
                        track = song,
                        isPlaying = song.isrc == nowPlayingIsrc,
                        accent = accent,
                        downloadState = a.downloadState,
                        onDownload = a.onDownload,
                        onCancelDownload = a.onCancelDownload,
                        onArtist = a.onArtist,
                        onClick = a.onClick,
                        onLongClick = a.onLongClick,
                        onMore = a.onMore,
                    )
                }
            }

            val albumHeader: @Composable (ListEntry.Album, Boolean, Boolean, Int, Boolean) -> Unit =
                { album, open, holdsPlaying, pos, last ->
                    if (vinyl) {
                        VinylAlbumHeader(album, open, holdsPlaying, accent, first = pos == 0, last = last, onToggle = { toggleAlbum(album) }, onLongClick = { openAlbumMenu(album) }, onMore = { openAlbumMenu(album) })
                    } else if (immersive) {
                        ImmersiveAlbumHeader(album, open, holdsPlaying, accent, last = last, onToggle = { toggleAlbum(album) }, onLongClick = { openAlbumMenu(album) }, onMore = { openAlbumMenu(album) })
                    } else {
                        ClassicAlbumHeader(album, open, holdsPlaying, accent, onToggle = { toggleAlbum(album) }, onLongClick = { openAlbumMenu(album) }, onMore = { openAlbumMenu(album) })
                    }
                }

            val albumChild: @Composable (ListEntry.Album, Int, Listed, Boolean, Int, Boolean) -> Unit =
                { album, position, item, holdsPlaying, pos, last ->
                    val lastInAlbum = position == album.items.lastIndex
                    val a = actionsFor(item)
                    val playingHere = item.value.isrc == nowPlayingIsrc
                    if (vinyl) {
                        VinylAlbumChild(album, position, item.value, playingHere, holdsPlaying, accent, lastInAlbum, last, a)
                    } else if (immersive) {
                        ImmersiveAlbumChild(album, position, item.value, playingHere, holdsPlaying, accent, lastInAlbum, last, a)
                    } else {
                        ClassicAlbumChild(album, position, item.value, playingHere, holdsPlaying, accent, lastInAlbum, a)
                    }
                }

            val threads = albumThreads(if (filtering) emptyList() else groupedEntries, folds, nowPlayingIsrc, accent)
            val threadX = if (vinyl) VinylRailX else if (immersive) ImmersiveRailX else ClassicRailX
            val threadFromY =
                if (vinyl) {
                    6.dp + VinylCover + 3.dp
                } else if (immersive) {
                    8.dp + ImmersiveCover + 4.dp
                } else {
                    8.dp + ClassicCover + 4.dp
                }
            val listBody: LazyListScope.(Boolean) -> Unit = { showHeader ->
                if (showHeader && !filtering) {
                    item(key = "header") { headerSlot() }
                }
                if (importSummary != null && !filtering) {
                    item(key = "import-summary") {
                        ImportSummaryCard(
                            summary = importSummary,
                            onDismiss = onDismissImportSummary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                }
                if (songs.isEmpty()) {
                    item(key = "empty") {
                        EmptyStateCard(
                            title = "Add songs to your playlist",
                            subtitle = "Search for songs and add them here.",
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            buttonLabel = "Find songs",
                            onButton = onAddSongs,
                        )
                    }
                } else if (offlineOnly && !searching && visible.isNotEmpty()) {
                    item(key = "offline-note") {
                        Text(
                            "${plural(visible.size, "downloaded song")} \u00B7 available offline",
                            style = MaterialTheme.typography.labelLarge,
                            color = ink(0.6f),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                        )
                    }
                } else if (filtering && visible.isEmpty()) {
                    item(key = "no-match") {
                        Text(
                            if (searching) {
                                "No ${if (offlineOnly) "downloaded " else ""}songs match \u201C${query.trim()}\u201D"
                            } else {
                                "No downloaded songs yet. Download this playlist to listen offline."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ink(0.6f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
                        )
                    }
                }
                val shown = if (filtering) flatEntries(visible) else groupedEntries
                val rowCount = shown.sumOf { e -> if (e is ListEntry.Album && folds.isOpen(e.id)) 1 + e.items.size else 1 }
                var rowPos = 0
                shown.forEach { entry ->
                    when (entry) {
                        is ListEntry.Single -> {
                            val loose = entry.item
                            val pos = rowPos++
                            item(key = "${loose.value.isrc}-${loose.index}") {
                                Box(Modifier.fillMaxWidth().animateItem()) { singleRow(loose, pos, pos == rowCount - 1) }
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
                                    Box(Modifier.fillMaxWidth().animateItem()) {
                                        albumHeader(entry, open, holdsPlaying, headerPos, headerPos == rowCount - 1)
                                    }
                                },
                                child = { position, item ->
                                    val pos = headerPos + 1 + position
                                    albumChild(entry, position, item, holdsPlaying, pos, pos == rowCount - 1)
                                },
                            )
                        }
                    }
                }
                item(key = "nav-space") { Box(Modifier.navigationBarsPadding()) }
            }
            if (settled) {
                val listInset = if (wide) (wideEdgeMargin() - 20.dp).coerceAtLeast(0.dp) else 0.dp
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = listInset).albumThreads(listState, threads, threadX, threadFromY),
                    state = listState,
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) { listBody(true) }
            } else {
                Spacer(Modifier.weight(1f))
            }
            nowPlaying()
        }
        }

        val menuTrack = menuIndex?.let { songs.getOrNull(it) }
        if (menuIndex != null && menuTrack != null) {
            val i = menuIndex!!
            TrackOptionsPanel(
                track = menuTrack,
                isFavorite = menuTrack.isrc in favoriteIsrcs,
                downloadState = states[menuTrack.isrc],
                local = menuTrack.isLocal,
                onDownload = { downloads.download(listOf(menuTrack)) },
                onRemoveDownload = { downloads.remove(listOf(menuTrack.isrc)) },
                canMoveUp = !filtering && canMoveTrack(rows, i, -1),
                canMoveDown = !filtering && canMoveTrack(rows, i, 1),
                onPlay = { onTrackSelected(menuTrack) },
                onToggleFavorite = { onToggleFavorite(menuTrack) },
                onGoToArtist = { if (splitArtists(menuTrack.artist).size > 1) artistPickTrack = menuTrack else onTrackArtist(menuTrack) },
                onShare = { shareTrack = menuTrack },
                onMoveUp = { viewModel.moveTrack(i, -1) },
                onMoveDown = { viewModel.moveTrack(i, 1) },
                onRemove = { viewModel.removeAt(i) },
                onDismiss = { menuIndex = null },
            )
        }

        val menuAlbum = albumMenuId?.let { id -> groupedEntries.firstOrNull { it is ListEntry.Album && it.id == id } as? ListEntry.Album }
        if (menuAlbum != null) {
            AlbumGroupMenu(
                album = menuAlbum,
                coverShape = RoundedCornerShape(10.dp),
                removeLabel = "Remove from playlist",
                canMoveUp = canMoveAlbum(rows, menuAlbum.id, -1),
                canMoveDown = canMoveAlbum(rows, menuAlbum.id, 1),
                showMove = !filtering && playlist != null,
                pendingDownloads = menuAlbum.tracks.count { !it.isLocal && downloadStates[it.isrc] != DownloadState.Done },
                onPlay = { onPlay(menuAlbum.tracks) },
                onShuffle = { onShuffle(menuAlbum.tracks) },
                onDownload = {
                    downloads.download(
                        menuAlbum.tracks.filter { !it.isLocal && downloadStates[it.isrc] != DownloadState.Done },
                        label = menuAlbum.title,
                    )
                },
                onMoveUp = { viewModel.moveAlbum(menuAlbum.id, -1) },
                onMoveDown = { viewModel.moveAlbum(menuAlbum.id, 1) },
                onUngroup = { viewModel.ungroupAlbum(menuAlbum.id) },
                onRemove = { viewModel.removeAlbum(menuAlbum.id) },
                onDismiss = { albumMenuId = null },
            )
        }

        shareTrack?.let { t ->
            ShareSheet(title = t.title, artist = t.artist, artUrl = t.albumArtUrl, onDismiss = { shareTrack = null })
        }
        artistPickTrack?.let { t ->
            ArtistPickerSheet(
                names = splitArtists(t.artist),
                albumTitle = t.album,
                onPick = { name -> onTrackArtist(t.copy(artist = name)) },
                onDismiss = { artistPickTrack = null },
            )
        }

        if (sheet == PlaylistSheet.Options) {
            val state = rememberModalBottomSheetState()
            GamutSheet(onDismiss = { sheet = PlaylistSheet.None }, sheetState = state, scrollable = true) {
                Column(Modifier.sheetContent(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SheetHeader(
                        title = name,
                        subtitle = plural(songs.size, "song"),
                        card = true,
                        leading = {
                            if (coverUrl.isNullOrBlank()) {
                                SheetCover(null, size = 64.dp, fallbackIcon = TablerIcons.Vinyl)
                            } else {
                                CoverImage(
                                    remember(coverUrl) { resolveCoverUrl(coverUrl, 160) },
                                    Modifier.size(64.dp).clip(SheetArtShape).thumbnailBorder(SheetArtShape),
                                )
                            }
                        },
                    )
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SheetTile(
                            icon = TablerIcons.Pencil,
                            label = "Edit playlist",
                            onClick = { closeSheet(state) { startEdit() } },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        if (songs.isNotEmpty()) {
                            SheetTile(
                                icon = TablerIcons.RowInsertTop,
                                label = "Manage playlist",
                                onClick = { closeSheet(state) { showManage = true } },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                    SheetCard {
                        SheetActionRow(
                            icon = TablerIcons.Photo,
                            label = "Change cover art",
                            onClick = {
                                pickQuickCover()
                                closeSheet(state)
                            },
                        )
                        if (streamedDownloaded > 0) {
                            SheetCardDivider()
                            SheetActionRow(
                                icon = TablerIcons.Close,
                                label = "Remove downloads",
                                onClick = { closeSheet(state) { confirmRemoveDownloads = true } },
                            )
                        }
                    }
                    SheetCard {
                        SheetActionRow(
                            icon = TablerIcons.Trash,
                            label = "Delete playlist",
                            onClick = { closeSheet(state) { confirmDelete = true } },
                            danger = true,
                        )
                    }
                }
            }
        }

        if (sheet == PlaylistSheet.Edit) {
            val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            GamutSheet(onDismiss = { sheet = PlaylistSheet.None }, sheetState = state) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SheetHeader(title = "Edit playlist", modifier = Modifier.padding(bottom = 16.dp))
                    val shownCover = draftCover ?: songs.lastOrNull()?.albumArtUrl
                    Box(Modifier.size(150.dp).pressScale(onClick = pickDraftCover)) {
                        if (shownCover.isNullOrBlank()) {
                            Box(
                                Modifier.fillMaxSize().clip(HeaderCoverShape).background(sheetInk(0.07f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(TablerIcons.Plus, "Add cover", tint = sheetInk(0.6f), modifier = Modifier.size(44.dp))
                            }
                        } else {
                            CoverImage(
                                remember(shownCover) { resolveCoverUrl(shownCover, 400) },
                                Modifier.fillMaxSize().clip(HeaderCoverShape).thumbnailBorder(HeaderCoverShape),
                            )
                        }
                        Box(
                            Modifier
                                .align(
                                    Alignment.BottomEnd,
                                ).padding(8.dp)
                                .size(34.dp)
                                .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(TablerIcons.Pencil, "Change cover", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (draftCover != null) {
                        Text(
                            "Use the last song's art instead",
                            style = MaterialTheme.typography.labelLarge,
                            color = sheetInk(0.7f),
                            modifier =
                                Modifier
                                    .padding(
                                        top = 10.dp,
                                    ).pressScale(onClick = { draftCover = null })
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    val style = MaterialTheme.typography.headlineMedium
                    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp).padding(top = 20.dp)) {
                        BasicTextField(
                            value = draftName,
                            onValueChange = { if (it.length <= MAX_NAME_LENGTH) draftName = it },
                            singleLine = true,
                            textStyle = style.copy(color = sheetInk(), textAlign = TextAlign.Center),
                            cursorBrush = SolidColor(sheetInk()),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    if (draftName.isEmpty()) {
                                        Text(
                                            "Playlist name",
                                            style = style,
                                            color = sheetInk(0.35f),
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(sheetInk(0.25f)))
                    }
                    SheetSectionLabel(
                        "Tags",
                        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 10.dp),
                    )
                    TagsEditor(tags = draftTags, onChange = {
                        draftTags.clear()
                        draftTags.addAll(it)
                    })
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SheetPill(TablerIcons.Close, "Cancel", { closeSheet(state) }, Modifier.height(56.dp))
                        SheetPrimaryButton("Save", { saveEdit() }, Modifier.weight(1f), enabled = draftName.isNotBlank())
                    }
                }
            }
        }

        if (showManage) {
            ManageTracksSheet(
                title = "Manage playlist",
                removeDescription = "Remove from playlist",
                tracks = songs,
                downloadStates = downloadStates,
                onDismiss = { showManage = false },
                onReorder = { viewModel.setTracks(it) },
                onRemove = { viewModel.removeTrack(it.isrc) },
                onDownloadAll = { downloads.download(streamed, label = name) },
                onCancelDownloads = { downloads.cancel(streamedIsrcs) },
                onRemoveDownloads = { downloads.remove(streamedIsrcs) },
            )
        }

        if (confirmDelete) {
            ConfirmDialog(
                title = "Delete playlist?",
                message =
                    "\u201C$name\u201D will be deleted." +
                        if (streamedDownloaded > 0) " Its downloaded songs will be removed from this device too." else "",
                confirmLabel = "Delete",
                danger = true,
                onConfirm = {
                    confirmDelete = false
                    if (streamedDownloaded > 0 || downloadUi.status == PlaylistDownloadStatus.Active) downloads.remove(streamedIsrcs)
                    viewModel.delete(onDone = onBack)
                },
                onDismiss = { confirmDelete = false },
            )
        }

        if (confirmRemoveDownloads) {
            ConfirmDialog(
                title = "Remove downloads?",
                message = "The songs stay in the playlist, but won't play offline until you download them again.",
                confirmLabel = "Remove",
                danger = true,
                onConfirm = {
                    confirmRemoveDownloads = false
                    downloads.remove(streamedIsrcs)
                },
                onDismiss = { confirmRemoveDownloads = false },
            )
        }
    }
}

@Composable
private fun OfflineChip(
    active: Boolean,
    compact: Boolean,
    onArt: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    val onFill = LocalCoverPalette.current.base
    val bg =
        when {
            active -> if (onArt) Color.White else ink()
            onArt -> Color.Black.copy(alpha = 0.35f)
            else -> ink(0.08f)
        }
    val fg =
        when {
            active -> if (onArt) Color.Black else onFill
            onArt -> Color.White
            else -> ink(0.85f)
        }
    Row(
        Modifier
            .height(36.dp)
            .pressScale(onClick = onClick, scaleDown = 0.95f, focusCorner = 18.dp)
            .clip(shape)
            .background(bg)
            .semantics {
                contentDescription = if (active) "Showing offline songs only" else "Show offline songs only"
                role = Role.Switch
                selected = active
            }.padding(horizontal = if (compact) 9.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (active) PhosphorIcons.Fill.CheckCircle else PhosphorIcons.Bold.ArrowCircleDown,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp),
        )
        if (!compact) {
            Spacer(Modifier.width(6.dp))
            Text("Offline", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1)
        }
    }
}

@Composable
private fun TopIcon(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    onArt: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(44.dp).then(if (enabled) Modifier.pressScale(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (onArt) Box(Modifier.size(36.dp).background(Color.Black.copy(alpha = 0.35f), CircleShape))
        Icon(icon, description, tint = if (onArt) Color.White else ink(if (enabled) 0.85f else 0.3f), modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SearchField(
    query: String,
    onChange: (String) -> Unit,
    onFocus: (Boolean) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onArt: Boolean = false,
) {
    val textStyle = MaterialTheme.typography.bodyLarge
    val fieldBg = if (onArt) Color.Black.copy(alpha = 0.35f) else ink(0.08f)
    val iconTint = if (onArt) Color.White.copy(alpha = 0.8f) else ink(0.6f)
    val hintTint = if (onArt) Color.White.copy(alpha = 0.6f) else ink(0.4f)
    val textTint = if (onArt) Color.White else ink()
    Row(
        modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(PillShape)
            .background(fieldBg)
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(PhosphorIcons.Bold.MagnifyingGlass, null, tint = iconTint, modifier = Modifier.size(18.dp))
        Box(Modifier.weight(1f).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) Text("Search in playlist", style = textStyle, color = hintTint, maxLines = 1)
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = textStyle.copy(color = textTint),
                cursorBrush = SolidColor(textTint),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onDone() }),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                        .onFocusChanged { onFocus(it.isFocused) },
            )
        }
        if (query.isNotEmpty()) {
            Box(Modifier.size(30.dp).pressScale(onClick = { onChange("") }), contentAlignment = Alignment.Center) {
                Icon(PhosphorIcons.Bold.X, "Clear search", tint = iconTint, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun PlaylistHeader(
    title: String,
    coverUrl: String?,
    tags: List<String>,
    songCount: Int,
    artistCount: Int,
    statusLine: String?,
    downloadUi: PlaylistDownloadUi,
    offline: Boolean,
    onDownload: () -> Unit,
    onMore: (() -> Unit)?,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (songCount > 0 || !coverUrl.isNullOrBlank()) {
            Box(Modifier.fillMaxWidth(0.62f).aspectRatio(1f)) {
                if (coverUrl.isNullOrBlank()) {
                    Box(Modifier.fillMaxSize().clip(HeaderCoverShape).background(ink(0.07f)), contentAlignment = Alignment.Center) {
                        Icon(PhosphorIcons.Bold.VinylRecord, null, tint = ink(0.6f), modifier = Modifier.size(56.dp))
                    }
                } else {
                    CoverImage(
                        remember(coverUrl) { resolveCoverUrl(coverUrl, 600) },
                        Modifier
                            .fillMaxSize()
                            .shadow(
                                22.dp,
                                HeaderCoverShape,
                                clip = false,
                                ambientColor = Color.Black.copy(alpha = 0.35f),
                                spotColor = Color.Black.copy(alpha = 0.35f),
                            ).clip(HeaderCoverShape)
                            .thumbnailBorder(HeaderCoverShape),
                    )
                }
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = ink(),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp).padding(top = 22.dp),
        )
        Text(
            when {
                songCount == 0 -> "Empty"
                offline -> "${plural(songCount, "song")} \u00B7 ${plural(artistCount, "artist")} \u00B7 Available offline"
                else -> "${plural(songCount, "song")} \u00B7 ${plural(artistCount, "artist")}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = ink(0.6f),
            modifier = Modifier.padding(top = 6.dp),
        )
        if (statusLine != null) {
            Text(
                statusLine,
                style = MaterialTheme.typography.labelLarge,
                color = if (downloadUi.status == PlaylistDownloadStatus.Active) MaterialTheme.colorScheme.primary else ink(0.6f),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (tags.isNotEmpty()) TagsRow(tags, Modifier.padding(horizontal = 24.dp).padding(top = 14.dp))
        if (songCount > 0 || onMore != null) {
            val onFill = LocalCoverPalette.current.base
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 20.dp, top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                if (songCount > 0) {
                    DownloadButton(
                        downloadUi,
                        onDownload,
                        size = 44.dp,
                        glyphSize = 26.dp,
                        accent = MaterialTheme.colorScheme.primary,
                        idleIcon = PhosphorIcons.Bold.ArrowCircleDown,
                        doneIcon = PhosphorIcons.Fill.CheckCircle,
                    )
                }
                if (onMore != null) {
                    Box(Modifier.size(44.dp).pressScale(onClick = onMore), contentAlignment = Alignment.Center) {
                        Icon(PhosphorIcons.Bold.DotsThreeVertical, "Playlist options", tint = ink(0.85f), modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                if (songCount > 0) {
                    Box(Modifier.size(44.dp).pressScale(onClick = onShuffle), contentAlignment = Alignment.Center) {
                        Icon(PhosphorIcons.Bold.Shuffle, "Shuffle", tint = ink(0.85f), modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(ink())
                            .pressScale(onClick = onPlay, scaleDown = 0.94f, focusCorner = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(PhosphorIcons.Fill.Play, "Play", tint = onFill, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WidePlaylistHero(
    title: String,
    coverUrl: String?,
    round: Boolean,
    tags: List<String>,
    songCount: Int,
    artistCount: Int,
    statusLine: String?,
    downloadUi: PlaylistDownloadUi,
    offline: Boolean,
    onDownload: () -> Unit,
    onMore: (() -> Unit)?,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    val shape: Shape = if (round) CircleShape else HeaderCoverShape
    WideHero(
        horizontalMargin = 20.dp,
        clearsTopBar = false,
        art = { size ->
            if (songCount > 0 || !coverUrl.isNullOrBlank()) {
                Box(Modifier.size(size)) {
                    if (coverUrl.isNullOrBlank()) {
                        Box(Modifier.fillMaxSize().clip(shape).background(ink(0.07f)), contentAlignment = Alignment.Center) {
                            Icon(PhosphorIcons.Bold.VinylRecord, null, tint = ink(0.6f), modifier = Modifier.size(56.dp))
                        }
                    } else {
                        CoverImage(
                            remember(coverUrl) { resolveCoverUrl(coverUrl, 600) },
                            Modifier
                                .fillMaxSize()
                                .shadow(
                                    22.dp,
                                    shape,
                                    clip = false,
                                    ambientColor = Color.Black.copy(alpha = 0.35f),
                                    spotColor = Color.Black.copy(alpha = 0.35f),
                                ).clip(shape)
                                .thumbnailBorder(shape),
                        )
                    }
                }
            }
        },
    ) {
        WideHeroTitle(title)
        Text(
            if (songCount == 0) "Empty" else "${plural(songCount, "song")} \u00B7 ${plural(artistCount, "artist")}",
            style = MaterialTheme.typography.bodyLarge,
            color = ink(0.6f),
            modifier = Modifier.padding(top = 6.dp),
        )
        if (statusLine != null) {
            Text(statusLine, style = MaterialTheme.typography.bodyMedium, color = ink(0.6f), modifier = Modifier.padding(top = 2.dp))
        }
        if (tags.isNotEmpty()) TagsRow(tags, Modifier.padding(top = 14.dp))
        if (offline) AvailableOfflineLine(Modifier.padding(top = if (tags.isNotEmpty()) 10.dp else 8.dp))
        if (songCount > 0 || onMore != null) {
            Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (songCount > 0) {
                    HeroPillButton("Play", PhosphorIcons.Fill.Play, onPlay, primary = true, autoFocus = true)
                    HeroPillButton("Shuffle", PhosphorIcons.Bold.Shuffle, onShuffle)
                    DownloadButton(
                        downloadUi,
                        onDownload,
                        size = 48.dp,
                        glyphSize = 24.dp,
                        idleIcon = PhosphorIcons.Bold.BoxArrowDown,
                        doneIcon = PhosphorIcons.Fill.Archive,
                    )
                }
                if (onMore != null) {
                    Box(Modifier.size(48.dp).pressScale(onClick = onMore), contentAlignment = Alignment.Center) {
                        Icon(PhosphorIcons.Bold.DotsThreeVertical, "Playlist options", tint = ink(0.85f), modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionPill(
    label: String,
    icon: ImageVector,
    filled: Boolean,
    onClick: () -> Unit,
) {
    val isLight = LocalCoverPalette.current.isLight
    val content = if (filled) (if (isLight) Color.White else Color.Black) else ink()
    Row(
        Modifier
            .pressScale(onClick = onClick)
            .background(if (filled) ink() else ink(0.10f), PillShape)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = content, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = content, modifier = Modifier.padding(start = 8.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.rowPress(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
): Modifier =
    composed {
        val source = remember { MutableInteractionSource() }
        val pulsed by source.collectIsPulsedAsState()
        val scale by animateFloatAsState(if (pulsed) 0.98f else 1f, tween(90), label = "row-press")
        graphicsLayer {
            scaleX = scale
            scaleY = scale
        }.onMenuKey(onLongClick)
            .focusRing(RoundedCornerShape(12.dp))
            .combinedClickable(interactionSource = source, indication = null, onClick = onClick, onLongClick = onLongClick)
    }

@Composable
private fun PlaylistTrackRow(
    track: Track,
    isPlaying: Boolean,
    accent: Color,
    downloadState: DownloadState?,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onArtist: (String) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMore: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .rowPress(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BadgedCover(local = track.isLocal) {
            CoverImage(remember(track.albumArtUrl) { resolveCoverUrl(track.albumArtUrl, 160) }, Modifier.size(54.dp).softCover())
        }
        Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isPlaying) NowPlayingBars(color = accent, modifier = Modifier.padding(end = 8.dp))
                ExplicitMark(track.isExplicit, ink(0.6f), size = 14.dp)
                Text(
                    track.title,
                    style =
                        MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                    color = if (isPlaying) accent else ink(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            ArtistLine(track.artist, track.album, onArtist, stackSize = 18.dp, modifier = Modifier.padding(vertical = 1.dp)) { m ->
                Text(
                    track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ink(0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = m,
                )
            }
        }
        TrackDownloadStatus(downloadState, onCancel = onCancelDownload, onRetry = onDownload, onDone = onMore, accent = accent)
        Box(Modifier.size(40.dp).pressScale(onClick = onMore), contentAlignment = Alignment.Center) {
            Icon(PhosphorIcons.Bold.DotsThreeVertical, "More options", tint = ink(0.7f), modifier = Modifier.size(20.dp))
        }
    }
}

private val VinylSleeveShape = RoundedCornerShape(4.dp)
private val VinylBlack = Color(0xFF121212)

private fun vinylLength(ms: Long): String {
    val minutes = (ms / 60_000L).toInt()
    return when {
        minutes >= 60 -> "${minutes / 60} hr ${minutes % 60} min"
        minutes >= 1 -> "$minutes min"
        else -> "${(ms / 1000L).toInt()} sec"
    }
}

@Composable
private fun VinylHeader(
    title: String,
    coverUrl: String?,
    tags: List<String>,
    songCount: Int,
    artistCount: Int,
    totalMs: Long,
    statusLine: String?,
    downloadUi: PlaylistDownloadUi,
    offline: Boolean,
    spinning: Boolean,
    onDownload: () -> Unit,
    onMore: (() -> Unit)?,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val angle: State<Float>? =
        if (spinning) {
            rememberInfiniteTransition(label = "vinyl-spin").animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart),
                label = "vinyl-angle",
            )
        } else {
            null
        }
    val summary =
        if (songCount == 0) {
            "Empty"
        } else {
            buildString {
                append(plural(songCount, "song"))
                append(" \u00B7 ")
                append(plural(artistCount, "artist"))
                if (totalMs > 0) append(" \u00B7 ${vinylLength(totalMs)}")
            }
        }

    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (songCount > 0) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                val sleeve = (maxWidth / 1.5f * 0.94f).coerceAtMost(260.dp)
                val disc = sleeve * 0.96f
                Box(Modifier.width(sleeve * 1.5f).height(sleeve).align(Alignment.Center)) {
                    Box(Modifier.size(disc).align(Alignment.CenterEnd)) {
                        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = angle?.value ?: 0f }) {
                            VinylDisc(coverUrl, accent)
                        }
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(
                                Brush.sweepGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.10f),
                                        Color.Transparent,
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.08f),
                                        Color.Transparent,
                                    ),
                                ),
                            )
                        }
                    }
                    Box(Modifier.size(sleeve).align(Alignment.CenterStart)) {
                        if (coverUrl.isNullOrBlank()) {
                            Box(
                                Modifier.fillMaxSize().clip(VinylSleeveShape).background(ink(0.07f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(PhosphorIcons.Bold.VinylRecord, null, tint = ink(0.6f), modifier = Modifier.size(56.dp))
                            }
                        } else {
                            CoverImage(
                                remember(coverUrl) { resolveCoverUrl(coverUrl, 600) },
                                Modifier
                                    .fillMaxSize()
                                    .shadow(
                                        18.dp,
                                        VinylSleeveShape,
                                        clip = false,
                                        ambientColor = Color.Black.copy(alpha = 0.35f),
                                        spotColor = Color.Black.copy(alpha = 0.45f),
                                    ).clip(VinylSleeveShape)
                                    .thumbnailBorder(VinylSleeveShape),
                            )
                        }
                    }
                }
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            color = ink(),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp).padding(top = 22.dp),
        )
        Text(
            summary,
            style = MaterialTheme.typography.bodyMedium,
            color = ink(0.6f),
            modifier = Modifier.padding(top = 4.dp),
        )
        if (statusLine != null) {
            Text(statusLine, style = MaterialTheme.typography.bodyMedium, color = ink(0.6f), modifier = Modifier.padding(top = 2.dp))
        }
        if (tags.isNotEmpty()) TagsRow(tags, Modifier.padding(horizontal = 24.dp).padding(top = 14.dp))
        if (offline) AvailableOfflineLine(Modifier.padding(top = if (tags.isNotEmpty()) 10.dp else 8.dp))
        if (songCount > 0 || onMore != null) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                if (songCount > 0) {
                    ActionPill("Play", PhosphorIcons.Fill.Play, filled = true, onClick = onPlay)
                    Spacer(Modifier.width(10.dp))
                    ActionPill("Shuffle", PhosphorIcons.Bold.Shuffle, filled = false, onClick = onShuffle)
                }
                Spacer(Modifier.weight(1f))
                if (songCount > 0) {
                    DownloadButton(
                        downloadUi,
                        onDownload,
                        size = 40.dp,
                        glyphSize = 22.dp,
                        idleIcon = PhosphorIcons.Bold.BoxArrowDown,
                        doneIcon = PhosphorIcons.Fill.Archive,
                    )
                }
                if (onMore != null) {
                    Box(Modifier.size(40.dp).pressScale(onClick = onMore), contentAlignment = Alignment.Center) {
                        Icon(PhosphorIcons.Bold.DotsThreeVertical, "Playlist options", tint = ink(0.85f), modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun VinylDisc(
    coverUrl: String?,
    accent: Color,
) {
    val hole = LocalCoverPalette.current.base
    Box(Modifier.fillMaxSize().clip(CircleShape).background(VinylBlack), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val groove = 3.dp.toPx()
            var radius = r * 0.40f
            while (radius < r * 0.96f) {
                drawCircle(Color.White.copy(alpha = 0.05f), radius = radius, style = Stroke(width = 1.dp.toPx()))
                radius += groove
            }
            drawCircle(Color.White.copy(alpha = 0.10f), radius = r * 0.62f, style = Stroke(width = 2.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.10f), radius = r * 0.80f, style = Stroke(width = 2.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.14f), radius = r * 0.985f, style = Stroke(width = 1.5.dp.toPx()))
        }
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val label = maxWidth * 0.36f
            Box(Modifier.size(label).clip(CircleShape).background(accent.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
                if (!coverUrl.isNullOrBlank()) {
                    CoverImage(remember(coverUrl) { resolveCoverUrl(coverUrl, 240) }, Modifier.fillMaxSize())
                }
                Box(Modifier.size(7.dp).clip(CircleShape).background(hole))
            }
        }
    }
}

private val TableInset = 20.dp
private val TableBlockRadius = 22.dp

private fun songLength(ms: Long): String {
    val seconds = ms / 1000L
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VinylTrackRow(
    label: String,
    first: Boolean,
    last: Boolean,
    track: Track,
    isPlaying: Boolean,
    accent: Color,
    downloadState: DownloadState?,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onArtist: (String) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMore: () -> Unit,
) {
    val top = if (first) TableBlockRadius else 0.dp
    val bottom = if (last) TableBlockRadius else 0.dp
    val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val fill by animateColorAsState(
        targetValue = if (isPlaying) accent.copy(alpha = 0.14f) else ink(if (pressed) 0.12f else 0.07f),
        animationSpec = tween(140),
        label = "table-row-fill",
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = TableInset)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(fill)
                .focusRing(shape)
                .combinedClickable(interactionSource = source, indication = null, onClick = onClick, onLongClick = onLongClick)
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterStart) {
                if (isPlaying) {
                    NowPlayingBars(color = accent)
                } else {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = ink(0.4f))
                }
            }
            BadgedCover(local = track.isLocal) {
                CoverImage(remember(track.albumArtUrl) { resolveCoverUrl(track.albumArtUrl, 160) }, Modifier.size(46.dp).softCover())
            }
            Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExplicitMark(track.isExplicit, ink(0.6f), size = 13.dp)
                    Text(
                        track.title,
                        style =
                            MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                        color = if (isPlaying) accent else ink(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                ArtistLine(track.artist, track.album, onArtist, stackSize = 16.dp, modifier = Modifier.padding(top = 2.dp)) { m ->
                    Text(
                        track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = ink(0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = m,
                    )
                }
            }
            if (track.durationMs > 0) {
                Text(
                    songLength(track.durationMs.toLong()),
                    style = MaterialTheme.typography.bodySmall,
                    color = ink(0.4f),
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            TrackDownloadStatus(downloadState, onCancel = onCancelDownload, onRetry = onDownload, onDone = onMore, accent = accent)
            Box(Modifier.size(40.dp).pressScale(onClick = onMore), contentAlignment = Alignment.Center) {
                Icon(PhosphorIcons.Bold.DotsThreeVertical, "More options", tint = ink(0.5f), modifier = Modifier.size(20.dp))
            }
        }
        if (!last) Spacer(Modifier.height(1.dp))
    }
}

private val TopBarHeight = 58.dp
private val ImmersiveOverlap = 110.dp

@Composable
private fun ImmersiveBackdrop(
    coverUrl: String,
    artHeight: Dp,
    listState: LazyListState,
) {
    val artPx = with(LocalDensity.current) { artHeight.toPx() }
    Box(
        Modifier
            .fillMaxWidth()
            .height(artHeight)
            .offset {
                val y = if (listState.firstVisibleItemIndex == 0) -listState.firstVisibleItemScrollOffset else -(artPx * 2f).roundToInt()
                IntOffset(0, y)
            }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(
                        0.40f to Color.Black,
                        0.60f to Color.Black.copy(alpha = 0.80f),
                        0.78f to Color.Black.copy(alpha = 0.40f),
                        0.92f to Color.Black.copy(alpha = 0.10f),
                        1f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        Crossfade(targetState = coverUrl, animationSpec = tween(400), label = "immersive-cover") { url ->
            CoverImage(remember(url) { resolveCoverUrl(url, 900) }, Modifier.fillMaxSize())
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.30f), 0.28f to Color.Transparent),
            ),
        )
    }
}

@Composable
private fun ImmersiveHeader(
    title: String,
    hasArt: Boolean,
    artSpace: Dp,
    tags: List<String>,
    songCount: Int,
    artistCount: Int,
    totalMs: Long,
    statusLine: String?,
    downloadUi: PlaylistDownloadUi,
    offline: Boolean,
    onDownload: () -> Unit,
    onMore: (() -> Unit)?,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    val summary =
        if (songCount == 0) {
            "Empty"
        } else {
            buildString {
                append(plural(songCount, "song"))
                append(" \u00B7 ")
                append(plural(artistCount, "artist"))
                if (totalMs > 0) append(" \u00B7 ${vinylLength(totalMs)}")
            }
        }
    Column(
        Modifier.fillMaxWidth().padding(top = if (hasArt) 0.dp else 8.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasArt) Spacer(Modifier.height(artSpace))
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = ink(),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 28.dp),
        )
        Text(
            summary,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.7.sp),
            color = ink(0.6f),
            modifier = Modifier.padding(top = 6.dp),
        )
        if (statusLine != null) {
            Text(statusLine, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.7.sp), color = ink(0.6f), modifier = Modifier.padding(top = 2.dp))
        }
        if (tags.isNotEmpty()) TagsRow(tags, Modifier.padding(horizontal = 24.dp).padding(top = 14.dp))
        if (offline) AvailableOfflineLine(Modifier.padding(top = if (tags.isNotEmpty()) 10.dp else 8.dp))
        if (songCount > 0 || onMore != null) {
            Row(
                Modifier.fillMaxWidth().padding(top = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (songCount > 0) {
                    ActionCircle(PhosphorIcons.Bold.Shuffle, "Shuffle", 46.dp, filled = false, onClick = onShuffle)
                    ActionCircle(PhosphorIcons.Fill.Play, "Play", 58.dp, filled = true, onClick = onPlay)
                    DownloadButton(
                        downloadUi,
                        onDownload,
                        size = 46.dp,
                        glyphSize = 22.dp,
                        idleIcon = PhosphorIcons.Bold.BoxArrowDown,
                        doneIcon = PhosphorIcons.Fill.Archive,
                    )
                }
                if (onMore != null) {
                    ActionCircle(PhosphorIcons.Bold.DotsThreeVertical, "Playlist options", 46.dp, filled = false, onClick = onMore)
                }
            }
        }
    }
}

@Composable
private fun ActionCircle(
    icon: ImageVector,
    description: String,
    size: Dp,
    filled: Boolean,
    onClick: () -> Unit,
) {
    val isLight = LocalCoverPalette.current.isLight
    val tint = if (filled) (if (isLight) Color.White else Color.Black) else ink()
    Box(
        Modifier
            .size(size)
            .pressScale(onClick = onClick)
            .background(if (filled) ink() else ink(0.12f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(size * 0.42f))
    }
}

@Composable
private fun ImmersiveTrackRow(
    last: Boolean,
    track: Track,
    isPlaying: Boolean,
    accent: Color,
    downloadState: DownloadState?,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onArtist: (String) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMore: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .rowPress(onClick = onClick, onLongClick = onLongClick)
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BadgedCover(local = track.isLocal) {
                CoverImage(remember(track.albumArtUrl) { resolveCoverUrl(track.albumArtUrl, 160) }, Modifier.size(48.dp).softCover())
            }
            Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPlaying) NowPlayingBars(color = accent, modifier = Modifier.padding(end = 8.dp))
                    ExplicitMark(track.isExplicit, ink(0.6f), size = 13.dp)
                    Text(
                        track.title,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium),
                        color = if (isPlaying) accent else ink(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                ArtistLine(track.artist, track.album, onArtist, stackSize = 16.dp, modifier = Modifier.padding(top = 2.dp)) { m ->
                    Text(
                        track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = ink(0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = m,
                    )
                }
            }
            TrackDownloadStatus(downloadState, onCancel = onCancelDownload, onRetry = onDownload, onDone = onMore, accent = accent)
            Box(Modifier.size(40.dp).pressScale(onClick = onMore), contentAlignment = Alignment.Center) {
                Icon(PhosphorIcons.Bold.DotsThreeVertical, "More options", tint = ink(0.5f), modifier = Modifier.size(20.dp))
            }
        }
        if (!last) Box(Modifier.fillMaxWidth().padding(start = 82.dp, end = 20.dp).height(1.dp).background(ink(0.07f)))
    }
}

@Composable
private fun TrackOptionsPanel(
    track: Track,
    isFavorite: Boolean,
    downloadState: DownloadState?,
    local: Boolean,
    onDownload: () -> Unit,
    onRemoveDownload: () -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onGoToArtist: () -> Unit,
    onShare: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val base = LocalCoverPalette.current.base
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(PanelShape)
                .background(base)
                .background(ink(0.08f))
                .padding(vertical = 8.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                CoverImage(resolveCoverUrl(track.albumArtUrl, 160), Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).thumbnailBorder(RoundedCornerShape(8.dp)))
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = ink(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ink(0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(ink(0.10f)))
            PanelAction(TablerIcons.PlayRegular, "Play", true) {
                onPlay()
                onDismiss()
            }
            if (!local) {
                when (downloadState) {
                    DownloadState.Done -> {
                        PanelAction(TablerIcons.CircleCheck, "Remove download", true) {
                            onRemoveDownload()
                            onDismiss()
                        }
                    }

                    null, is DownloadState.Failed -> {
                        PanelAction(TablerIcons.CircleArrowDown, "Download", true) {
                            onDownload()
                            onDismiss()
                        }
                    }

                    else -> {
                        Unit
                    }
                }
            }
            PanelAction(
                if (isFavorite) TablerIcons.HeartFilled else TablerIcons.Heart,
                if (isFavorite) "Remove from Favorites" else "Add to Favorites",
                true,
            ) {
                onToggleFavorite()
                onDismiss()
            }
            PanelAction(TablerIcons.User, if (splitArtists(track.artist).size > 1) "Go to artist\u2026" else "Go to artist", true) {
                onGoToArtist()
                onDismiss()
            }
            PanelAction(TablerIcons.Share, "Share", true) {
                onShare()
                onDismiss()
            }
            PanelAction(TablerIcons.ArrowUp, "Move up", canMoveUp) {
                onMoveUp()
                onDismiss()
            }
            PanelAction(TablerIcons.ArrowDown, "Move down", canMoveDown) {
                onMoveDown()
                onDismiss()
            }
            PanelAction(TablerIcons.Trash, "Remove from playlist", true) {
                onRemove()
                onDismiss()
            }
        }
    }
}

@Composable
private fun PanelAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else 0.3f
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.pressScale(onClick = onClick, scaleDown = 0.98f) else Modifier)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = ink(0.85f * alpha), modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = ink(alpha), modifier = Modifier.padding(start = 16.dp))
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    danger: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val base = LocalCoverPalette.current.base
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(PanelShape)
                .background(base)
                .background(ink(0.08f))
                .padding(24.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = ink())
            Text(message, style = MaterialTheme.typography.bodyMedium, color = ink(0.7f), modifier = Modifier.padding(top = 10.dp))
            Row(
                Modifier.fillMaxWidth().padding(top = 22.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Cancel",
                    style = MaterialTheme.typography.titleMedium,
                    color = ink(0.8f),
                    modifier = Modifier.pressScale(onClick = onDismiss).padding(horizontal = 16.dp, vertical = 10.dp),
                )
                Text(
                    confirmLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (danger) DangerColor else ink(),
                    modifier = Modifier.pressScale(onClick = onConfirm).padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

private fun plural(
    n: Int,
    word: String,
) = if (n == 1) "1 $word" else "$n ${word}s"

private class SongActions(
    val downloadState: DownloadState?,
    val onDownload: () -> Unit,
    val onCancelDownload: () -> Unit,
    val onArtist: (String) -> Unit,
    val onClick: () -> Unit,
    val onLongClick: () -> Unit,
    val onMore: () -> Unit,
)

@Composable
private fun AlbumChildTrailing(
    actions: SongActions,
    moreTint: Float,
) {
    TrackDownloadStatus(
        actions.downloadState,
        onCancel = actions.onCancelDownload,
        onRetry = actions.onDownload,
        onDone = actions.onMore,
    )
    Box(Modifier.size(40.dp).pressScale(onClick = actions.onMore), contentAlignment = Alignment.Center) {
        Icon(PhosphorIcons.Bold.DotsThreeVertical, "More options", tint = ink(moreTint), modifier = Modifier.size(20.dp))
    }
}

private val ClassicCover = 54.dp
private val ClassicRailX = 24.dp + ClassicCover / 2

@Composable
private fun ClassicAlbumHeader(
    album: ListEntry.Album,
    expanded: Boolean,
    holdsPlaying: Boolean,
    accent: Color,
    onToggle: () -> Unit,
    onLongClick: () -> Unit,
    onMore: () -> Unit,
) {
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .rowPress(onClick = onToggle, onLongClick = onLongClick)
                .padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = if (expanded) 12.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumHeaderContent(
                album = album,
                expanded = expanded,
                playing = holdsPlaying && !expanded,
                accent = accent,
                cover = {
                    CoverImage(remember(album.coverUrl) { resolveCoverUrl(album.coverUrl, 160) }, Modifier.size(ClassicCover).softCover())
                },
                onMore = onMore,
            )
        }
    }
}

@Composable
private fun ClassicAlbumChild(
    album: ListEntry.Album,
    position: Int,
    track: Track,
    playing: Boolean,
    holdsPlaying: Boolean,
    accent: Color,
    lastInAlbum: Boolean,
    actions: SongActions,
) {
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .rowPress(onClick = actions.onClick, onLongClick = actions.onLongClick)
                .padding(start = ClassicRailX + RailChildInset, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumChildContent(
                number = position + 1,
                track = track,
                showArtist = showsArtistInAlbum(track, album),
                playing = playing,
                accent = accent,
                onArtist = actions.onArtist,
                trailing = { AlbumChildTrailing(actions, 0.7f) },
            )
        }
    }
}

private val VinylCover = 46.dp
private val VinylRailX = TableInset + 16.dp + 28.dp + VinylCover / 2

private fun tableShape(
    first: Boolean,
    last: Boolean,
): RoundedCornerShape {
    val top = if (first) TableBlockRadius else 0.dp
    val bottom = if (last) TableBlockRadius else 0.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VinylAlbumHeader(
    album: ListEntry.Album,
    expanded: Boolean,
    holdsPlaying: Boolean,
    accent: Color,
    first: Boolean,
    last: Boolean,
    onToggle: () -> Unit,
    onLongClick: () -> Unit,
    onMore: () -> Unit,
) {
    val shape = tableShape(first, last)
    val lit = holdsPlaying && !expanded
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val fill by animateColorAsState(
        targetValue = if (lit) accent.copy(alpha = 0.14f) else ink(if (pressed) 0.12f else 0.07f),
        animationSpec = tween(140),
        label = "table-album-fill",
    )
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = TableInset)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(fill)
                    .focusRing(shape)
                    .combinedClickable(interactionSource = source, indication = null, onClick = onToggle, onLongClick = onLongClick)
                    .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = if (expanded) 10.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterStart) {
                    Icon(TablerIcons.Stack, null, tint = ink(0.4f), modifier = Modifier.size(16.dp))
                }
                AlbumHeaderContent(
                    album = album,
                    expanded = expanded,
                    playing = lit,
                    accent = accent,
                    cover = {
                        CoverImage(remember(album.coverUrl) { resolveCoverUrl(album.coverUrl, 160) }, Modifier.size(VinylCover).softCover())
                    },
                    onMore = onMore,
                    titleStyle = MaterialTheme.typography.bodyLarge,
                    subtitleStyle = MaterialTheme.typography.bodySmall,
                    subtitleColor = ink(0.55f),
                )
            }
            if (!last) Spacer(Modifier.height(1.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VinylAlbumChild(
    album: ListEntry.Album,
    position: Int,
    track: Track,
    playing: Boolean,
    holdsPlaying: Boolean,
    accent: Color,
    lastInAlbum: Boolean,
    last: Boolean,
    actions: SongActions,
) {
    val shape = tableShape(first = false, last = last)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val fill by animateColorAsState(
        targetValue = if (playing) accent.copy(alpha = 0.14f) else ink(if (pressed) 0.12f else 0.07f),
        animationSpec = tween(140),
        label = "table-album-child-fill",
    )
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = TableInset)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(fill)
                    .focusRing(shape)
                    .combinedClickable(interactionSource = source, indication = null, onClick = actions.onClick, onLongClick = actions.onLongClick)
                    .padding(start = VinylRailX - TableInset + RailChildInset, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlbumChildContent(
                    number = position + 1,
                    track = track,
                    showArtist = showsArtistInAlbum(track, album),
                    playing = playing,
                    accent = accent,
                    onArtist = actions.onArtist,
                    trailing = { AlbumChildTrailing(actions, 0.5f) },
                )
            }
            if (!last) Spacer(Modifier.height(1.dp))
        }
    }
}

private val ImmersiveCover = 48.dp
private val ImmersiveRailX = 20.dp + ImmersiveCover / 2

@Composable
private fun ImmersiveAlbumHeader(
    album: ListEntry.Album,
    expanded: Boolean,
    holdsPlaying: Boolean,
    accent: Color,
    last: Boolean,
    onToggle: () -> Unit,
    onLongClick: () -> Unit,
    onMore: () -> Unit,
) {
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .rowPress(onClick = onToggle, onLongClick = onLongClick)
                    .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = if (expanded) 12.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlbumHeaderContent(
                    album = album,
                    expanded = expanded,
                    playing = holdsPlaying && !expanded,
                    accent = accent,
                    cover = {
                        CoverImage(remember(album.coverUrl) { resolveCoverUrl(album.coverUrl, 160) }, Modifier.size(ImmersiveCover).softCover())
                    },
                    onMore = onMore,
                    titleStyle = MaterialTheme.typography.bodyLarge,
                    subtitleStyle = MaterialTheme.typography.bodySmall,
                    subtitleColor = ink(0.55f),
                )
            }
            if (!expanded && !last) Box(Modifier.fillMaxWidth().padding(start = 82.dp, end = 20.dp).height(1.dp).background(ink(0.07f)))
        }
    }
}

@Composable
private fun ImmersiveAlbumChild(
    album: ListEntry.Album,
    position: Int,
    track: Track,
    playing: Boolean,
    holdsPlaying: Boolean,
    accent: Color,
    lastInAlbum: Boolean,
    last: Boolean,
    actions: SongActions,
) {
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .rowPress(onClick = actions.onClick, onLongClick = actions.onLongClick)
                    .padding(start = ImmersiveRailX + RailChildInset, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlbumChildContent(
                    number = position + 1,
                    track = track,
                    showArtist = showsArtistInAlbum(track, album),
                    playing = playing,
                    accent = accent,
                    onArtist = actions.onArtist,
                    trailing = { AlbumChildTrailing(actions, 0.5f) },
                )
            }
            if (lastInAlbum && !last) Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(1.dp).background(ink(0.07f)))
        }
    }
}
