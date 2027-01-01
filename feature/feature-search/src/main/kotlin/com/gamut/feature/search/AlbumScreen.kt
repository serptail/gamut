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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import com.gamut.core.designsystem.TablerIcons
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.bold.ArrowLeft
import com.adamglin.phosphoricons.bold.DotsThreeVertical
import com.adamglin.phosphoricons.bold.Shuffle
import com.adamglin.phosphoricons.fill.Play
import com.gamut.core.designsystem.AcrylicCircleButton
import com.gamut.core.designsystem.AcrylicHost
import com.gamut.core.designsystem.AlbumStyle
import com.gamut.core.designsystem.ArtPlaceholder
import com.gamut.core.designsystem.ArtistLine
import com.gamut.core.designsystem.ArtistPickerSheet
import com.gamut.core.designsystem.CoverTheme
import com.gamut.core.designsystem.ExplicitMark
import com.gamut.core.designsystem.HeroListSkeleton
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.LocalNavSettled
import com.gamut.core.designsystem.NowPlayingBars
import com.gamut.core.designsystem.ShareSheet
import com.gamut.core.designsystem.TransparentStatusBar
import com.gamut.core.designsystem.artTileColor
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.bounceOnPress
import com.gamut.core.designsystem.collectIsPulsedAsState
import com.gamut.core.designsystem.creditIncludes
import com.gamut.core.designsystem.focusRing
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.isWideLayout
import com.gamut.core.designsystem.pressScale
import com.gamut.core.designsystem.rememberArtistTap
import com.gamut.core.designsystem.splitArtists
import com.gamut.core.designsystem.thumbnailBorder
import com.gamut.core.model.Track
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt
import com.gamut.core.designsystem.WideHero
import com.gamut.core.designsystem.WideHeroTitle
import com.gamut.core.designsystem.HeroPillButton
import com.gamut.core.designsystem.wideEdgeMargin
import com.gamut.core.designsystem.rememberListColumns
import com.gamut.core.designsystem.onMenuKey

@HiltViewModel
class AlbumViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: DiscoverRepository,
    ) : ViewModel() {
        private val _state = MutableStateFlow<AlbumDetails?>(null)
        val state: StateFlow<AlbumDetails?> = _state.asStateFlow()
        private val _failed = MutableStateFlow(false)
        val failed: StateFlow<Boolean> = _failed.asStateFlow()

        /** With [failed]: the album is listed but no source has songs for it, so Retry would not help. */
        private val _noSongs = MutableStateFlow(false)
        val noSongs: StateFlow<Boolean> = _noSongs.asStateFlow()
        private val _artistImage = MutableStateFlow<String?>(null)
        val artistImage: StateFlow<String?> = _artistImage.asStateFlow()
        private val _refreshFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

        val refreshFailed: SharedFlow<Unit> = _refreshFailed.asSharedFlow()

        private val item =
            DiscoverItem(
                id = savedStateHandle.get<String>("id").orEmpty(),
                title = savedStateHandle.get<String>("title").orEmpty(),
                subtitle = savedStateHandle.get<String>("subtitle").orEmpty(),
                imageUrl = savedStateHandle.get<String>("art").orEmpty(),
            )
        private var loadJob: Job? = null

        init {
            load(force = false)
        }

        fun refresh() = load(force = true)

        private fun load(force: Boolean) {
            if (loadJob?.isActive == true) return
            loadJob =
                viewModelScope.launch {
                    val hadContent = _state.value != null
                    if (!hadContent) {
                        _failed.value = false
                        _noSongs.value = false
                    }
                    when (val result = repository.albumLoad(item, force)) {
                        is AlbumLoad.Loaded -> {
                            val album = result.album
                            _state.value = album
                            _failed.value = false
                            _noSongs.value = false
                            _artistImage.value = repository.artistPhotoFor(album.artist, album.title) ?: _artistImage.value
                        }

                        AlbumLoad.Empty ->
                            if (hadContent) {
                                _refreshFailed.tryEmit(Unit)
                            } else {
                                _noSongs.value = true
                                _failed.value = true
                            }

                        is AlbumLoad.Failed ->
                            if (hadContent) {
                                _refreshFailed.tryEmit(Unit)
                            } else {
                                _noSongs.value = false
                                _failed.value = true
                            }
                    }
                }
        }
    }

@Composable
fun AlbumScreen(
    viewModel: AlbumViewModel,
    onBack: () -> Unit,
    onTrackSelected: (Track, List<Track>) -> Unit,
    onShuffle: ((List<Track>) -> Unit)? = null,
    style: AlbumStyle = AlbumStyle.Classic,
    onTrackArtist: (Track) -> Unit = {},
    favoriteIsrcs: Set<String> = emptySet(),
    onToggleFavorite: (Track) -> Unit = {},
    playlists: List<TrackPlaylistOption> = emptyList(),
    onAddToPlaylist: (Track, String) -> Unit = { _, _ -> },
    nowPlayingIsrc: String? = null,
    nowPlaying: @Composable () -> Unit = {},
) {
    val album by viewModel.state.collectAsStateWithLifecycle()
    val failed by viewModel.failed.collectAsStateWithLifecycle()
    val noSongs by viewModel.noSongs.collectAsStateWithLifecycle()
    val artistImage by viewModel.artistImage.collectAsStateWithLifecycle()
    var artistPickTrack by remember { mutableStateOf<Track?>(null) }
    val refresh =
        rememberSlingshotRefresh(
            enabled = album != null,
            onRefresh = { viewModel.refresh() },
        )
    val notifier = com.gamut.core.designsystem.LocalNotifier.current
    LaunchedEffect(viewModel) {
        viewModel.refreshFailed.collect { notifier.error("Couldn't refresh this album") }
    }
    val palette = LocalCoverPalette.current
    TransparentStatusBar(darkIcons = palette.isLight)
    val settled = LocalNavSettled.current
    var searching by rememberSaveable { mutableStateOf(false) }
    var songQuery by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val wide = isWideLayout()
    LaunchedEffect(searching) {
        if (searching) listState.animateScrollToItem(if (wide) 0 else 1)
    }
    AlbumActionsHost(
        loadTracks = { album?.tracks },
        favoriteIsrcs = favoriteIsrcs,
        onToggleFavorite = onToggleFavorite,
        playlists = playlists,
        onAddToPlaylist = onAddToPlaylist,
        onPlay = onTrackSelected,
    ) {
    CoverTheme(palette) {
        var actionsTrack by remember { mutableStateOf<Track?>(null) }
        var shareTrack by remember { mutableStateOf<Track?>(null) }
        var pickerTrack by remember { mutableStateOf<Track?>(null) }
        val accent = MaterialTheme.colorScheme.primary
        val soft = style == AlbumStyle.Soft
        AcrylicHost(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .nestedScroll(refresh.connection)
                        .then(
                            if (soft) {
                                Modifier.drawBehind {
                                    drawRect(
                                        Brush.verticalGradient(
                                            colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                                            endY = size.height * 0.6f,
                                        ),
                                    )
                                }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    val value = album
                    when {
                        value != null && settled -> {
                            val onPlayAlbum = { value.tracks.firstOrNull()?.let { onTrackSelected(it, value.tracks) }; Unit }
                            val onArtistName = { name: String -> value.tracks.firstOrNull()?.let { onTrackArtist(it.copy(artist = name)) }; Unit }
                            val heroContent: @Composable () -> Unit = {
                                val shuffleAlbum = onShuffle?.let { shuffle -> { shuffle(value.tracks) } }
                                if (wide) {
                                    WideAlbumHero(
                                        album = value,
                                        artistImageUrl = artistImage,
                                        style = style,
                                        onPlay = onPlayAlbum,
                                        onShuffle = shuffleAlbum,
                                        onArtist = onArtistName,
                                    )
                                } else when (style) {
                                    AlbumStyle.Soft -> {
                                        SoftAlbumHero(
                                            album = value,
                                            artistImageUrl = artistImage,
                                            onPlay = onPlayAlbum,
                                            onShuffle = shuffleAlbum,
                                            onArtist = onArtistName,
                                        )
                                    }

                                    AlbumStyle.Full -> {
                                        FullAlbumHero(
                                            album = value,
                                            artistImageUrl = artistImage,
                                            onPlay = onPlayAlbum,
                                            onShuffle = shuffleAlbum,
                                            onArtist = onArtistName,
                                        )
                                    }

                                    AlbumStyle.Classic -> {
                                        AlbumHero(
                                            album = value,
                                            artistImageUrl = artistImage,
                                            onPlay = onPlayAlbum,
                                            onShuffle = shuffleAlbum,
                                            onArtist = onArtistName,
                                        )
                                    }
                                }
                            }
                            val needle = songQuery.trim()
                            val visible =
                                remember(value.tracks, needle) {
                                    value.tracks.withIndex().filter { (_, t) ->
                                        needle.isEmpty() ||
                                            t.title.contains(needle, ignoreCase = true) ||
                                            t.artist.contains(needle, ignoreCase = true)
                                    }
                                }
                            val columns = if (isWideLayout()) rememberListColumns() else 1
                            val trackRow: @Composable (Int, IndexedValue<Track>, Boolean, Boolean) -> Unit =
                                { position, indexed, firstRow, lastRow ->
                                    val index = indexed.index
                                    val track = indexed.value
                                    val showArtist = !creditIncludes(track.artist, value.artist)
                                    val onArtist = { name: String -> onTrackArtist(track.copy(artist = name)) }
                                    val isPlaying = track.isrc == nowPlayingIsrc
                                    when (style) {
                                        AlbumStyle.Soft -> {
                                            SoftTrackRow(
                                                number = index + 1,
                                                track = track,
                                                showArtist = showArtist,
                                                first = firstRow,
                                                last = lastRow,
                                                onArtist = onArtist,
                                                isPlaying = isPlaying,
                                                accent = accent,
                                                onMore = { actionsTrack = it },
                                            ) { picked -> onTrackSelected(picked, value.tracks) }
                                        }

                                        AlbumStyle.Full -> {
                                            FullTrackRow(
                                                number = index + 1,
                                                track = track,
                                                showArtist = showArtist,
                                                last = lastRow,
                                                onArtist = onArtist,
                                                isPlaying = isPlaying,
                                                accent = accent,
                                                onMore = { actionsTrack = it },
                                            ) { picked -> onTrackSelected(picked, value.tracks) }
                                        }

                                        AlbumStyle.Classic -> {
                                            AlbumTrackRow(
                                                number = index + 1,
                                                track = track,
                                                showArtist = showArtist,
                                                onArtist = onArtist,
                                                isPlaying = isPlaying,
                                                accent = accent,
                                                onMore = { actionsTrack = it },
                                            ) { picked -> onTrackSelected(picked, value.tracks) }
                                        }
                                    }
                                                                }
                            val trackItems: LazyListScope.() -> Unit = {
                                if (searching) {
                                    item(key = "album-search") {
                                        AlbumSongSearch(
                                            query = songQuery,
                                            onQueryChange = { songQuery = it },
                                            onClose = {
                                                searching = false
                                                songQuery = ""
                                            },
                                        )
                                    }
                                    if (visible.isEmpty()) {
                                        item(key = "album-search-empty") {
                                            Text(
                                                "No songs match \u201C$needle\u201D",
                                                color = ink(0.6f),
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                                            )
                                        }
                                    }
                                }
                                if (columns > 1) {
                                    itemsIndexed(
                                        visible.chunked(columns),
                                        key = { _, chunk -> "${chunk.first().value.isrc}-${chunk.first().index}" },
                                    ) { rowIndex, chunk ->
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = wideEdgeMargin() - 12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        ) {
                                            chunk.forEachIndexed { cell, indexed ->
                                                Box(Modifier.weight(1f)) { trackRow(rowIndex * columns + cell, indexed, true, true) }
                                            }
                                            repeat(columns - chunk.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                } else {
                                    itemsIndexed(visible, key = { _, iv -> "${iv.value.isrc}-${iv.index}" }) { position, indexed ->
                                        trackRow(position, indexed, position == 0, position == visible.lastIndex)
                                    }
                                }
                                item(key = "nav-space") { Box(Modifier.navigationBarsPadding()) }
                            }
                            LazyColumn(
                                Modifier.fillMaxSize().offset { IntOffset(0, refresh.pull.coerceAtLeast(0f).roundToInt()) },
                                state = listState,
                                contentPadding = PaddingValues(bottom = 24.dp),
                            ) {
                                item(key = "hero") { heroContent() }
                                trackItems()
                            }
                            SlingshotIndicator(refresh)
                            BackButton(onBack)
                            val albumActions = LocalAlbumActions.current
                            AlbumTopActions(
                                searching = searching,
                                onSearch = {
                                    searching = !searching
                                    if (!searching) songQuery = ""
                                },
                                onRefresh = { refresh.trigger() },
                                onMore = {
                                    albumActions?.invoke(
                                        DiscoverItem(id = value.id, title = value.title, subtitle = value.artist, imageUrl = value.imageUrl.orEmpty()),
                                    )
                                },
                                modifier =
                                    Modifier
                                        .align(if (wide) Alignment.TopStart else Alignment.TopEnd)
                                        .statusBarsPadding()
                                        .padding(top = 12.dp, start = if (wide) 76.dp else 0.dp, end = if (wide) 0.dp else 20.dp),
                            )
                        }

                        value == null && failed -> {
                            BackButton(onBack)
                            Column(
                                Modifier.align(Alignment.Center).padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Text(
                                    if (noSongs) "No songs are available for this album." else "Couldn\u2019t load this album.",
                                    color = ink(0.6f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center,
                                )
                                if (noSongs) {
                                    Text(
                                        "It\u2019s listed in the catalog, but none of the sources has its tracks right now.",
                                        color = ink(0.45f),
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                    )
                                } else {
                                    HeroPillButton(
                                        "Retry",
                                        TablerIcons.Refresh,
                                        onClick = { viewModel.refresh() },
                                        primary = true,
                                        autoFocus = true,
                                    )
                                }
                            }
                        }

                        else -> {
                            HeroListSkeleton()
                            BackButton(onBack)
                        }
                    }
                }
                nowPlaying()
            }
        }

        actionsTrack?.let { t ->
            TrackActionsSheet(
                track = t,
                isFavorite = t.isrc in favoriteIsrcs,
                onDismiss = { actionsTrack = null },
                onShare = {
                    actionsTrack = null
                    shareTrack = t
                },
                onToggleFavorite = { onToggleFavorite(t) },
                onAddToPlaylist = {
                    actionsTrack = null
                    pickerTrack = t
                },
                onGoToArtist = {
                    actionsTrack = null
                    if (splitArtists(t.artist).size > 1) artistPickTrack = t else onTrackArtist(t)
                },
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
        pickerTrack?.let { t ->
            SavedInSheet(
                track = t,
                playlists = playlists,
                accent = accent,
                showFavorites = false,
                onAddToPlaylist = { id -> onAddToPlaylist(t, id) },
                onDismiss = { pickerTrack = null },
            )
        }
        shareTrack?.let { t -> ShareSheet(trackId = t.youtubeVideoId ?: t.isrc, title = t.title, artist = t.artist, artUrl = t.albumArtUrl, onDismiss = { shareTrack = null }) }
    }
    }
}

@Composable
private fun AlbumTopActions(
    searching: Boolean,
    onSearch: () -> Unit,
    onRefresh: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AcrylicCircleButton(onClick = onRefresh, size = 44.dp) {
            Icon(TablerIcons.Refresh, "Refresh album", tint = ink(), modifier = Modifier.size(20.dp))
        }
        AcrylicCircleButton(onClick = onSearch, size = 44.dp) {
            Icon(
                if (searching) TablerIcons.Close else TablerIcons.Search,
                if (searching) "Close song search" else "Search songs in this album",
                tint = ink(),
                modifier = Modifier.size(20.dp),
            )
        }
        AcrylicCircleButton(onClick = onMore, size = 44.dp) {
            Icon(PhosphorIcons.Bold.DotsThreeVertical, "Album options", tint = ink(), modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun AlbumSongSearch(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ink(0.07f))
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(TablerIcons.Search, null, tint = ink(0.6f), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).focusRequester(focus),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink()),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text("Search in this album", style = MaterialTheme.typography.bodyLarge, color = ink(0.45f))
                    }
                    inner()
                }
            },
        )
        Box(
            Modifier.size(36.dp).clip(CircleShape).bounceClickable(role = Role.Button, onClickLabel = "Close search", onClick = onClose, focusShape = CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(TablerIcons.Close, "Close search", tint = ink(0.55f), modifier = Modifier.size(16.dp)) }
    }
}

@Composable
private fun AlbumHero(
    album: AlbumDetails,
    artistImageUrl: String?,
    onPlay: () -> Unit,
    onShuffle: (() -> Unit)?,
    onArtist: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 68.dp),
    ) {
        Box(
            Modifier
                .padding(horizontal = 44.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .shadow(
                    elevation = 22.dp,
                    shape = RoundedCornerShape(16.dp),
                    ambientColor = Color.Black.copy(alpha = 0.26f),
                    spotColor = Color.Black.copy(alpha = 0.38f),
                ).clip(RoundedCornerShape(16.dp))
                .background(artTileColor())
                .thumbnailBorder(RoundedCornerShape(16.dp)),
        ) {
            SubcomposeAsyncImage(
                model = album.imageUrl,
                contentDescription = album.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = {},
                error = { ArtPlaceholder() },
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 28.dp, end = 20.dp, top = 28.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    album.title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, lineHeight = 30.sp),
                    color = ink(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.size(8.dp))
                ArtistLine(
                    credit = album.artist,
                    albumTitle = album.title,
                    onArtist = onArtist,
                    stackSize = 24.dp,
                    showSingle = true,
                    singlePhoto = artistImageUrl,
                ) { m ->
                    Text(
                        album.artist,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = ink(0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = m,
                    )
                }
                AlbumMeta(albumMeta(album), Modifier.padding(top = 6.dp))
            }
            if (onShuffle != null) {
                AlbumCircle(PhosphorIcons.Bold.Shuffle, "Shuffle", 44.dp, filled = false, onClick = onShuffle)
                Spacer(Modifier.width(8.dp))
            }
            AlbumCircle(PhosphorIcons.Fill.Play, "Play", 56.dp, filled = true, onClick = onPlay)
        }
    }
}

private val SoftInset = 20.dp
private val SoftBlockRadius = 22.dp
private val SoftArtShape = RoundedCornerShape(24.dp)

private fun softBlockShape(
    first: Boolean,
    last: Boolean,
): RoundedCornerShape {
    val top = if (first) SoftBlockRadius else 0.dp
    val bottom = if (last) SoftBlockRadius else 0.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

private fun formatAlbumLength(ms: Long): String {
    val minutes = (ms / 60_000L).toInt().coerceAtLeast(1)
    return if (minutes >= 60) "${minutes / 60} hr ${minutes % 60} min" else "$minutes min"
}

private fun formatSongLength(ms: Long): String {
    val seconds = ms / 1000L
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

@Composable
private fun WideAlbumHero(
    album: AlbumDetails,
    artistImageUrl: String?,
    style: AlbumStyle,
    onPlay: () -> Unit,
    onShuffle: (() -> Unit)?,
    onArtist: (String) -> Unit,
) {
    val totalMs = remember(album) { album.tracks.sumOf { it.durationMs.toLong() } }
    val count = if (album.tracks.size == 1) "1 song" else "${album.tracks.size} songs"
    val summary = if (totalMs > 0) "$count \u00B7 ${formatAlbumLength(totalMs)}" else count
    val artShape =
        when (style) {
            AlbumStyle.Soft -> SoftArtShape
            AlbumStyle.Full -> RoundedCornerShape(28.dp)
            AlbumStyle.Classic -> RoundedCornerShape(14.dp)
        }
    WideHero(
        art = { size ->
            Box(
                Modifier
                    .size(size)
                    .shadow(
                        elevation = 16.dp,
                        shape = artShape,
                        ambientColor = Color.Black.copy(alpha = 0.16f),
                        spotColor = Color.Black.copy(alpha = 0.26f),
                    ).clip(artShape)
                    .background(artTileColor())
                    .thumbnailBorder(artShape),
            ) {
                SubcomposeAsyncImage(
                    model = album.imageUrl,
                    contentDescription = album.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    loading = {},
                    error = { ArtPlaceholder() },
                )
            }
        },
    ) {
        WideHeroTitle(album.title)
        Spacer(Modifier.size(8.dp))
        ArtistLine(
            credit = album.artist,
            albumTitle = album.title,
            onArtist = onArtist,
            stackSize = 26.dp,
            showSingle = true,
            singlePhoto = artistImageUrl,
        ) { m ->
            Text(
                album.artist,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = ink(0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = m,
            )
        }
        Text(summary, style = MaterialTheme.typography.bodyMedium, color = ink(0.5f), modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HeroPillButton("Play", PhosphorIcons.Fill.Play, onPlay, primary = true, autoFocus = true)
            if (onShuffle != null) HeroPillButton("Shuffle", PhosphorIcons.Bold.Shuffle, onShuffle)
        }
    }
}

@Composable
private fun SoftAlbumHero(
    album: AlbumDetails,
    artistImageUrl: String?,
    onPlay: () -> Unit,
    onShuffle: (() -> Unit)?,
    onArtist: (String) -> Unit,
) {
    val totalMs = remember(album) { album.tracks.sumOf { it.durationMs.toLong() } }
    val count = if (album.tracks.size == 1) "1 song" else "${album.tracks.size} songs"
    val summary = if (totalMs > 0) "$count \u00B7 ${formatAlbumLength(totalMs)}" else count

    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 64.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .padding(horizontal = 56.dp)
                .widthIn(max = 280.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .shadow(
                    elevation = 16.dp,
                    shape = SoftArtShape,
                    ambientColor = Color.Black.copy(alpha = 0.16f),
                    spotColor = Color.Black.copy(alpha = 0.26f),
                ).clip(SoftArtShape)
                .background(artTileColor())
                .thumbnailBorder(SoftArtShape),
        ) {
            SubcomposeAsyncImage(
                model = album.imageUrl,
                contentDescription = album.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = {},
                error = { ArtPlaceholder() },
            )
        }

        Text(
            album.title,
            style =
                MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                ),
            color = ink(),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 24.dp),
        )
        Spacer(Modifier.size(6.dp))
        ArtistLine(
            credit = album.artist,
            albumTitle = album.title,
            onArtist = onArtist,
            stackSize = 22.dp,
            showSingle = true,
            singlePhoto = artistImageUrl,
        ) { m ->
            Text(
                album.artist,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = ink(0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = m,
            )
        }
        AlbumMeta(summary, Modifier.padding(top = 6.dp), TextAlign.Center)

        Row(
            Modifier
                .padding(top = 20.dp)
                .clip(RoundedCornerShape(50))
                .background(ink(0.07f))
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onShuffle != null) AlbumDeckButton(PhosphorIcons.Bold.Shuffle, "Shuffle", 44.dp, filled = false, onClick = onShuffle)
            AlbumDeckButton(PhosphorIcons.Fill.Play, "Play", 52.dp, filled = true, onClick = onPlay)
        }
    }
}

@Composable
private fun SoftTrackRow(
    number: Int,
    track: Track,
    showArtist: Boolean,
    first: Boolean,
    last: Boolean,
    onArtist: (String) -> Unit,
    isPlaying: Boolean,
    accent: Color,
    onMore: (Track) -> Unit,
    onClick: (Track) -> Unit,
) {
    val shape = softBlockShape(first, last)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val active = hovered || pressed
    val fill by animateColorAsState(
        targetValue =
            if (isPlaying) {
                accent.copy(alpha = 0.14f)
            } else {
                ink(
                    if (pressed) {
                        0.12f
                    } else if (hovered) {
                        0.09f
                    } else {
                        0.07f
                    },
                )
            },
        animationSpec = tween(140),
        label = "softRowFill",
    )

    Column(Modifier.fillMaxWidth().padding(horizontal = SoftInset)) {
        Row(
            Modifier
                .fillMaxWidth()
                .bounceOnPress(interaction, 0.98f)
                .clip(shape)
                .background(fill)
                .onMenuKey { onMore(track) }
                .focusRing(shape)
                .hoverable(interaction)
                .clickable(interactionSource = interaction, indication = null) { onClick(track) }
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterStart) {
                if (active) {
                    Icon(PhosphorIcons.Fill.Play, null, tint = ink(), modifier = Modifier.size(14.dp))
                } else if (isPlaying) {
                    NowPlayingBars(color = accent)
                } else {
                    Text(
                        number.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = ink(0.4f),
                    )
                }
            }
            Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExplicitMark(track.isExplicit, ink(0.55f))
                    Text(
                        track.title,
                        color = if (isPlaying) accent else ink(),
                        style =
                            MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (showArtist) {
                    ArtistLine(track.artist, track.album, onArtist, stackSize = 16.dp, modifier = Modifier.padding(top = 2.dp)) { m ->
                        Text(
                            track.artist,
                            color = ink(0.55f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = m,
                        )
                    }
                }
            }
            if (track.durationMs > 0) {
                Text(
                    formatSongLength(track.durationMs.toLong()),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = ink(0.4f),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            AlbumMoreButton { onMore(track) }
        }
        if (!last) Spacer(Modifier.height(1.dp))
    }
}

@Composable
private fun FullAlbumHero(
    album: AlbumDetails,
    artistImageUrl: String?,
    onPlay: () -> Unit,
    onShuffle: (() -> Unit)?,
    onArtist: (String) -> Unit,
) {
    val totalMs = remember(album) { album.tracks.sumOf { it.durationMs.toLong() } }
    val count = if (album.tracks.size == 1) "1 song" else "${album.tracks.size} songs"
    val summary = if (totalMs > 0) "$count \u00B7 ${formatAlbumLength(totalMs)}" else count

    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.9f)) {
            Box(Modifier.fillMaxSize().meltIntoPage().background(artTileColor())) {
                SubcomposeAsyncImage(
                    model = album.imageUrl,
                    contentDescription = album.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    loading = {},
                    error = { ArtPlaceholder() },
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.28f), 0.22f to Color.Transparent),
                    ),
                )
            }
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = 6.dp),
            ) {
                Text(
                    album.title,
                    style =
                        MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                        ),
                    color = ink(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.size(6.dp))
                ArtistLine(
                    credit = album.artist,
                    albumTitle = album.title,
                    onArtist = onArtist,
                    stackSize = 22.dp,
                    showSingle = true,
                    singlePhoto = artistImageUrl,
                ) { m ->
                    Text(
                        album.artist,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = ink(0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = m,
                    )
                }
                AlbumMeta(summary, Modifier.padding(top = 6.dp))
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumCircle(PhosphorIcons.Fill.Play, "Play", 56.dp, filled = true, onClick = onPlay)
            if (onShuffle != null) {
                Spacer(Modifier.width(10.dp))
                AlbumCircle(PhosphorIcons.Bold.Shuffle, "Shuffle", 46.dp, filled = false, onClick = onShuffle)
            }
        }
    }
}

@Composable
private fun FullTrackRow(
    number: Int,
    track: Track,
    showArtist: Boolean,
    last: Boolean,
    onArtist: (String) -> Unit,
    isPlaying: Boolean,
    accent: Color,
    onMore: (Track) -> Unit,
    onClick: (Track) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val active = hovered || pressed
    val tint by animateColorAsState(
        targetValue = ink(if (pressed) 0.10f else if (hovered) 0.06f else 0f),
        animationSpec = tween(140),
        label = "fullRowTint",
    )

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .bounceOnPress(interaction, 0.985f)
                .drawBehind { drawRect(tint) }
                .onMenuKey { onMore(track) }
                .focusRing(RoundedCornerShape(0.dp))
                .hoverable(interaction)
                .clickable(interactionSource = interaction, indication = null) { onClick(track) }
                .padding(start = 24.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(30.dp), contentAlignment = Alignment.CenterStart) {
                if (active) {
                    Icon(PhosphorIcons.Fill.Play, null, tint = ink(), modifier = Modifier.size(14.dp))
                } else if (isPlaying) {
                    NowPlayingBars(color = accent)
                } else {
                    Text(number.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = ink(0.4f))
                }
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExplicitMark(track.isExplicit, ink(0.55f))
                    Text(
                        track.title,
                        color = if (isPlaying) accent else ink(),
                        style =
                            MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (showArtist) {
                    ArtistLine(track.artist, track.album, onArtist, stackSize = 16.dp, modifier = Modifier.padding(top = 2.dp)) { m ->
                        Text(
                            track.artist,
                            color = ink(0.55f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = m,
                        )
                    }
                }
            }
            if (track.durationMs > 0) {
                Text(
                    formatSongLength(track.durationMs.toLong()),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = ink(0.4f),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            AlbumMoreButton { onMore(track) }
        }
        if (!last) Box(Modifier.fillMaxWidth().padding(start = 54.dp, end = 24.dp).height(1.dp).background(ink(0.07f)))
    }
}

@Composable
private fun ArtistAvatar(
    url: String?,
    artist: String,
) {
    val modifier = Modifier.size(24.dp).clip(CircleShape)
    if (url != null) {
        Box(modifier.thumbnailBorder(CircleShape)) {
            ArtistAvatarFallback()
            AsyncImage(
                model = url,
                contentDescription = artist,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    } else {
        Box(modifier) { ArtistAvatarFallback() }
    }
}

@Composable
private fun AlbumTrackRow(
    number: Int,
    track: Track,
    showArtist: Boolean,
    onArtist: (String) -> Unit,
    isPlaying: Boolean,
    accent: Color,
    onMore: (Track) -> Unit,
    onClick: (Track) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val pulsed by interaction.collectIsPulsedAsState()
    val active = hovered || pressed

    val scale by animateFloatAsState(
        targetValue = if (pulsed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "rowScale",
    )
    val tint by animateColorAsState(
        targetValue =
            ink(
                if (pressed) {
                    0.10f
                } else if (hovered) {
                    0.06f
                } else {
                    0f
                },
            ),
        animationSpec = tween(140),
        label = "rowTint",
    )

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }.clip(RoundedCornerShape(12.dp))
            .drawBehind { drawRect(tint) }
            .onMenuKey { onMore(track) }
            .focusRing(RoundedCornerShape(12.dp))
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null) { onClick(track) }
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(32.dp), contentAlignment = Alignment.CenterStart) {
            if (active) {
                Icon(PhosphorIcons.Fill.Play, null, tint = ink(), modifier = Modifier.size(14.dp))
            } else if (isPlaying) {
                NowPlayingBars(color = accent)
            } else {
                Text(
                    number.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = ink(0.4f),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExplicitMark(track.isExplicit, ink(0.55f))
                Text(
                    track.title,
                    color = if (isPlaying) accent else ink(),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            if (showArtist) {
                ArtistLine(track.artist, track.album, onArtist, stackSize = 16.dp, modifier = Modifier.padding(vertical = 2.dp)) { m ->
                    Text(
                        track.artist,
                        color = ink(0.55f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = m,
                    )
                }
            }
        }
        if (track.durationMs > 0) {
            Text(
                formatSongLength(track.durationMs.toLong()),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = ink(0.4f),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        AlbumMoreButton { onMore(track) }
    }
}

@Composable
private fun AlbumMoreButton(onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .bounceClickable(focusShape = CircleShape, role = Role.Button, onClickLabel = "More options", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(PhosphorIcons.Bold.DotsThreeVertical, "More options", tint = ink(0.5f), modifier = Modifier.size(22.dp)) }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    AcrylicCircleButton(
        onClick = onBack,
        modifier = Modifier.statusBarsPadding().padding(start = 20.dp, top = 12.dp),
        size = 44.dp,
    ) {
        Icon(PhosphorIcons.Bold.ArrowLeft, "Back", tint = ink(), modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ArtistAvatarFallback() {
    ArtPlaceholder(iconFraction = 0.6f)
}

private fun albumMeta(album: AlbumDetails): String {
    val totalMs = album.tracks.sumOf { it.durationMs.toLong() }
    val count = if (album.tracks.size == 1) "1 song" else "${album.tracks.size} songs"
    return if (totalMs > 0) "$count  \u00B7  ${formatAlbumLength(totalMs)}" else count
}

@Composable
private fun AlbumMeta(
    text: String,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp, fontFeatureSettings = "tnum"),
        color = ink(0.55f),
        textAlign = textAlign,
        modifier = modifier,
    )
}

@Composable
private fun AlbumCircle(
    icon: ImageVector,
    description: String,
    size: Dp,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLight = LocalCoverPalette.current.isLight
    val tint = if (filled) (if (isLight) Color.White else Color.Black) else ink()
    Box(
        modifier
            .size(size)
            .pressScale(onClick = onClick)
            .background(if (filled) ink() else ink(0.12f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(size * 0.42f))
    }
}

@Composable
private fun AlbumDeckButton(
    icon: ImageVector,
    description: String,
    size: Dp,
    filled: Boolean,
    onClick: () -> Unit,
) {
    val isLight = LocalCoverPalette.current.isLight
    val glyph = if (filled) (if (isLight) Color.White else Color.Black) else ink(0.85f)
    Box(
        Modifier
            .size(size)
            .pressScale(onClick = onClick)
            .background(if (filled) ink() else Color.Transparent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = glyph, modifier = Modifier.size(size * 0.42f))
    }
}
