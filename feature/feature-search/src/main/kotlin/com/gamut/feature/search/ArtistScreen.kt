package com.gamut.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.bold.ArrowLeft
import com.adamglin.phosphoricons.bold.ArrowRight
import com.adamglin.phosphoricons.bold.Check
import com.adamglin.phosphoricons.bold.DotsThreeVertical
import com.adamglin.phosphoricons.bold.Plus
import com.adamglin.phosphoricons.bold.Shuffle
import com.adamglin.phosphoricons.fill.Play
import com.gamut.core.designsystem.ArtPlaceholder
import com.gamut.core.designsystem.ArtistLine
import com.gamut.core.designsystem.ArtistPickerSheet
import com.gamut.core.designsystem.ArtistStyle
import com.gamut.core.designsystem.CoverTheme
import com.gamut.core.designsystem.ExplicitMark
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.LocalNavSettled
import com.gamut.core.designsystem.NowPlayingBars
import com.gamut.core.designsystem.ShareSheet
import com.gamut.core.designsystem.TrackRowSkeleton
import com.gamut.core.designsystem.TransparentStatusBar
import com.gamut.core.designsystem.VerticalTabs
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.fadeEdges
import com.gamut.core.designsystem.focusRing
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.isWideLayout
import com.gamut.core.designsystem.pressScale
import com.gamut.core.designsystem.rememberArtistTap
import com.gamut.core.designsystem.shimmer
import com.gamut.core.designsystem.splitArtists
import com.gamut.core.designsystem.squareArtUrl
import com.gamut.core.designsystem.thumbArtUrl
import com.gamut.core.designsystem.thumbnailBorder
import com.gamut.core.model.Track
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.gamut.core.designsystem.WideHero
import com.gamut.core.designsystem.WideHeroTitle
import com.gamut.core.designsystem.autoFocusOnTv
import com.gamut.core.designsystem.elasticColumn
import com.gamut.core.designsystem.elasticRow

@HiltViewModel
class ArtistViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: DiscoverRepository,
    ) : ViewModel() {
        private val artistId = savedStateHandle.get<String>("artistId")?.toLongOrNull()
        private val _state = MutableStateFlow<ArtistDetails?>(null)
        val state: StateFlow<ArtistDetails?> = _state.asStateFlow()
        private val _followKey = MutableStateFlow<String?>(null)
        val followKey: StateFlow<String?> = _followKey.asStateFlow()
        private val _failed = MutableStateFlow(false)
        val failed: StateFlow<Boolean> = _failed.asStateFlow()
        private val _refreshFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

        val refreshFailed: SharedFlow<Unit> = _refreshFailed.asSharedFlow()

        private var resolvedId: Long? = artistId
        private var loadJob: Job? = null

        suspend fun albumTracks(item: DiscoverItem): List<Track>? = repository.album(item)?.tracks

        @Volatile private var discovery: List<Track> = emptyList()

        fun withDiscovery(
            queue: List<Track>,
            picked: Track,
        ): List<Track> {
            val own = queue.mapTo(HashSet()) { it.isrc }
            val extra = discovery.filter { it.isrc !in own }
            if (extra.isEmpty()) return queue
            val at = queue.indexOfFirst { it.isrc == picked.isrc }.coerceAtLeast(0)
            val out = ArrayList<Track>(queue.size + extra.size)
            out.addAll(queue.subList(0, at + 1))
            var next = 0
            queue.subList(at + 1, queue.size).forEachIndexed { n, track ->
                out += track
                if ((n + 1) % OWN_RUN == 0 && next < extra.size) out += extra[next++]
            }
            while (next < extra.size) out += extra[next++]
            return out
        }

        private val artistName = savedStateHandle.get<String>("artistName").orEmpty()

        init {
            load(force = false)
        }

        fun refresh() = load(force = true)

        private fun load(force: Boolean) {
            if (force) {
                loadJob?.cancel()
            } else if (loadJob?.isActive == true) {
                return
            }
            loadJob =
                viewModelScope.launch {
                    val hadContent = _state.value != null
                    if (!hadContent) _failed.value = false
                    val id = resolvedId ?: repository.findArtistId(artistName).also { resolvedId = it }
                    _followKey.value = id?.let { "deezer:$it" }
                    if (force) id?.let { repository.invalidateArtist(it) }
                    val base = id?.let { repository.artistOverview(it) }
                    if (base == null) {
                        if (hadContent) _refreshFailed.tryEmit(Unit) else _failed.value = true
                        return@launch
                    }
                    _state.value = base
                    _failed.value = false
                    loadDetails(base)
                }
        }

        private suspend fun loadDetails(base: ArtistDetails) =
            coroutineScope {
                launch {
                    val similar = repository.similarArtists(base)
                    _state.update { it?.copy(similar = similar) }
                    discovery = runCatching { repository.similarTracks(similar) }.getOrDefault(emptyList())
                }
                launch { loadPortrait(base) }
                if (base.songsLoaded) return@coroutineScope
                val full = repository.artistSongs(base)
                _state.update { it?.copy(songs = full.songs, latestSongs = full.latestSongs, albums = full.albums, songsLoaded = true) }
            }

        private suspend fun loadPortrait(base: ArtistDetails) {
            repeat(4) { attempt ->
                val photo = repository.artistPhoto(base)
                if (photo != null) {
                    _state.update { it?.copy(imageUrl = photo) }
                    return
                }
                if (attempt < 3) delay(1_500L * (attempt + 1))
            }
        }

        private companion object {
            const val OWN_RUN = 4
        }
    }

@Composable
fun ArtistScreen(
    viewModel: ArtistViewModel = viewModel(),
    onBack: () -> Unit,
    onTrackSelected: (Track, List<Track>) -> Unit,
    onAlbumSelected: (DiscoverItem) -> Unit = {},
    onSimilarArtist: (String) -> Unit = {},
    onTrackArtist: (Track) -> Unit = {},
    favoriteIsrcs: Set<String> = emptySet(),
    onToggleFavorite: (Track) -> Unit = {},
    playlists: List<TrackPlaylistOption> = emptyList(),
    onAddToPlaylist: (Track, String) -> Unit = { _, _ -> },
    nowPlayingIsrc: String? = null,
    nowPlaying: @Composable () -> Unit = {},
    followedKeys: Set<String> = emptySet(),
    onToggleFollow: (key: String, name: String, imageUrl: String?) -> Unit = { _, _, _ -> },
    style: ArtistStyle = ArtistStyle.Classic,
) {
    val playFrom: (Track, List<Track>) -> Unit = { picked, queue -> onTrackSelected(picked, viewModel.withDiscovery(queue, picked)) }
    val artist by viewModel.state.collectAsStateWithLifecycle()
    val failed by viewModel.failed.collectAsStateWithLifecycle()
    val palette = LocalCoverPalette.current
    TransparentStatusBar(darkIcons = palette.isLight)
    val settled = LocalNavSettled.current
    val wide = isWideLayout()
    CoverTheme(palette) {
        AlbumActionsHost(
            loadTracks = viewModel::albumTracks,
            favoriteIsrcs = favoriteIsrcs,
            onToggleFavorite = onToggleFavorite,
            playlists = playlists,
            onAddToPlaylist = onAddToPlaylist,
            onPlay = onTrackSelected,
        ) {
        if (artist == null || !settled) {
            Box(Modifier.fillMaxSize().statusBarsPadding()) {
                if (!failed) {
                    if (wide) {
                        Row(Modifier.fillMaxSize().padding(top = 78.dp, start = 56.dp, end = 24.dp, bottom = 24.dp)) {
                            Box(Modifier.weight(0.38f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                Box(
                                    Modifier
                                        .widthIn(max = 300.dp)
                                        .fillMaxWidth(0.92f)
                                        .aspectRatio(1f)
                                        .clip(CircleShape)
                                        .shimmer(),
                                )
                            }
                            Column(Modifier.weight(0.62f).padding(start = 12.dp)) { repeat(4) { TrackRowSkeleton() } }
                        }
                    } else {
                        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                            Spacer(Modifier.height(78.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(112.dp).clip(CircleShape).shimmer())
                                Column(Modifier.padding(start = 18.dp)) {
                                    Box(Modifier.width(160.dp).height(22.dp).clip(RoundedCornerShape(6.dp)).shimmer())
                                    Spacer(Modifier.height(10.dp))
                                    Box(Modifier.width(96.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).shimmer())
                                }
                            }
                            Spacer(Modifier.height(28.dp))
                            repeat(4) { TrackRowSkeleton() }
                        }
                    }
                }
                Box(
                    Modifier.padding(start = 10.dp, top = 14.dp).size(44.dp).pressScale(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(PhosphorIcons.Bold.ArrowLeft, "Back", tint = ink(), modifier = Modifier.size(22.dp))
                }
                if (failed) {
                    Column(
                        Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text("Couldn\u2019t load this artist.", color = ink(0.6f))
                        com.gamut.core.designsystem.HeroPillButton(
                            "Retry",
                            com.gamut.core.designsystem.TablerIcons.Refresh,
                            onClick = { viewModel.refresh() },
                            primary = true,
                            autoFocus = true,
                        )
                    }
                }
            }
            return@AlbumActionsHost
        }
        val value = artist ?: return@AlbumActionsHost
        val refresh = rememberSlingshotRefresh(enabled = true, onRefresh = { viewModel.refresh() })
        val failedNotifier = com.gamut.core.designsystem.LocalNotifier.current
        LaunchedEffect(viewModel) {
            viewModel.refreshFailed.collect { failedNotifier.error("Couldn\u2019t refresh this artist") }
        }
        val followKey by viewModel.followKey.collectAsStateWithLifecycle()
        val notifier = com.gamut.core.designsystem.LocalNotifier.current
        val following = followKey != null && followKey in followedKeys
        val onFollowClick: () -> Unit = {
            followKey?.let { key ->
                onToggleFollow(key, value.name, value.imageUrl)
                if (following) notifier.info("Unfollowed ${value.name}") else notifier.success("Following ${value.name}")
            }
        }
        val tabs = listOf("Overview", "Songs", "Albums", "Latest")
        var actionsTrack by remember { mutableStateOf<Track?>(null) }
        var shareTrack by remember { mutableStateOf<Track?>(null) }
        var artistPickTrack by remember { mutableStateOf<Track?>(null) }
        var pickerTrack by remember { mutableStateOf<Track?>(null) }
        val accent = MaterialTheme.colorScheme.primary
        var selectedTab by androidx.compose.runtime.saveable
            .rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
        val playAll: () -> Unit = { value.popular.firstOrNull()?.let { playFrom(it, value.popular) } }
        val shuffleAll: () -> Unit = {
            val pool = value.songs.ifEmpty { value.popular }.shuffled()
            pool.firstOrNull()?.let { playFrom(it, pool) }
        }
        Box(Modifier.fillMaxSize().nestedScroll(refresh.connection)) {
            if (style == ArtistStyle.Full) {
                FullArtistPage(
                    artist = value,
                    tabs = tabs,
                    selectedTab = selectedTab,
                    onTab = { selectedTab = it },
                    onPlay = playAll,
                    onShuffle = shuffleAll,
                    wide = wide,
                    onBack = onBack,
                    onTrack = playFrom,
                    onAlbum = onAlbumSelected,
                    onSimilarArtist = onSimilarArtist,
                    nowPlayingIsrc = nowPlayingIsrc,
                    accent = accent,
                    onMore = { actionsTrack = it },
                    following = following,
                    onFollowClick = onFollowClick,
                    nowPlaying = nowPlaying,
                )
            } else if (style == ArtistStyle.Showcase) {
                ShowcaseArtistPage(
                    artist = value,
                    onPlay = playAll,
                    onShuffle = shuffleAll,
                    wide = wide,
                    onBack = onBack,
                    onTrack = playFrom,
                    onAlbum = onAlbumSelected,
                    onSimilarArtist = onSimilarArtist,
                    nowPlayingIsrc = nowPlayingIsrc,
                    accent = accent,
                    onMore = { actionsTrack = it },
                    following = following,
                    onFollowClick = onFollowClick,
                    nowPlaying = nowPlaying,
                )
            } else {
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 10.dp, end = 24.dp, top = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(44.dp).pressScale(onClick = onBack), contentAlignment = Alignment.Center) {
                            Icon(PhosphorIcons.Bold.ArrowLeft, "Back", tint = ink(), modifier = Modifier.size(22.dp))
                        }
                        if (selectedTab != 0) {
                            Text(
                                value.name,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = ink(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(start = 8.dp),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        Box(Modifier.size(44.dp).pressScale(onClick = { refresh.trigger() }), contentAlignment = Alignment.Center) {
                            Icon(
                                com.gamut.core.designsystem.TablerIcons.Refresh,
                                "Refresh artist",
                                tint = ink(),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        VerticalTabs(
                            labels = tabs,
                            selected = selectedTab,
                            onSelect = { selectedTab = it },
                            modifier = Modifier.fillMaxHeight().padding(start = 12.dp),
                        )
                        Crossfade(selectedTab, label = "artist-tab", modifier = Modifier.weight(1f)) { tab ->
                            when (tab) {
                                0 -> {
                                    ArtistOverview(
                                        artist = value,
                                        wide = wide,
                                        onTrack = { picked -> playFrom(picked, value.popular) },
                                        nowPlayingIsrc = nowPlayingIsrc,
                                        accent = accent,
                                        onMore = { actionsTrack = it },
                                        onAlbum = onAlbumSelected,
                                        onArtist = onSimilarArtist,
                                        onViewAll = { selectedTab = 1 },
                                        onViewAllAlbums = { selectedTab = 2 },
                                        following = following,
                                        onFollowClick = onFollowClick,
                                        onPlay = playAll,
                                        onShuffle = shuffleAll,
                                    )
                                }

                                1 -> {
                                    TrackList(
                                        value.songs,
                                        loading = !value.songsLoaded,
                                        wide = wide,
                                        nowPlayingIsrc = nowPlayingIsrc,
                                        accent = accent,
                                        onMore = { actionsTrack = it },
                                    ) { picked -> playFrom(picked, value.songs) }
                                }

                                2 -> {
                                    AlbumGrid(value.albums, onAlbumSelected, wide)
                                }

                                else -> {
                                    TrackList(
                                        value.latestSongs,
                                        loading = !value.songsLoaded,
                                        wide = wide,
                                        nowPlayingIsrc = nowPlayingIsrc,
                                        accent = accent,
                                        onMore = { actionsTrack = it },
                                    ) { picked -> playFrom(picked, value.latestSongs) }
                                }
                            }
                        }
                    }
                    nowPlaying()
                }
            }
            SlingshotIndicator(refresh)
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
        artistPickTrack?.let { t ->
            ArtistPickerSheet(
                names = splitArtists(t.artist),
                albumTitle = t.album,
                onPick = { name -> onTrackArtist(t.copy(artist = name)) },
                onDismiss = { artistPickTrack = null },
            )
        }
        shareTrack?.let { t -> ShareSheet(trackId = t.youtubeVideoId ?: t.isrc, title = t.title, artist = t.artist, artUrl = t.albumArtUrl, onDismiss = { shareTrack = null }) }
            }
}
}

@Composable
private fun ArtistOverview(
    artist: ArtistDetails,
    wide: Boolean = false,
    onTrack: (Track) -> Unit,
    nowPlayingIsrc: String?,
    accent: Color,
    onMore: (Track) -> Unit,
    onAlbum: (DiscoverItem) -> Unit,
    onArtist: (String) -> Unit,
    onViewAll: () -> Unit,
    onViewAllAlbums: () -> Unit,
    following: Boolean,
    onFollowClick: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    if (wide) {
        LazyColumn(
            Modifier.fillMaxSize().fadeEdges().elasticColumn(top = false),
            contentPadding = PaddingValues(start = 12.dp, bottom = 24.dp),
        ) {
            item(key = "wide-hero") {
                WideHero(
                    horizontalMargin = 12.dp,
                    clearsTopBar = false,
                    art = { size ->
                        SubcomposeAsyncImage(
                            model = artist.imageUrl,
                            contentDescription = artist.name,
                            modifier = Modifier.size(size).clip(CircleShape).thumbnailBorder(CircleShape),
                            contentScale = ContentScale.Crop,
                            loading = { ArtistPlaceholder() },
                            error = { ArtistPlaceholder() },
                        )
                    },
                ) {
                    WideHeroTitle(artist.name)
                    ArtistMeta(artistMeta(artist), Modifier.padding(top = 6.dp))
                    ArtistControls(
                        hasSongs = artist.popular.isNotEmpty(),
                        following = following,
                        onFollowClick = onFollowClick,
                        onPlay = onPlay,
                        onShuffle = onShuffle,
                        modifier = Modifier.padding(top = 18.dp),
                        playModifier = Modifier.autoFocusOnTv(),
                    )
                }
            }
            overviewBody(artist, true, onTrack, nowPlayingIsrc, accent, onMore, onAlbum, onArtist, onViewAll, onViewAllAlbums, endPad = 24.dp)
        }
    } else {
        LazyColumn(
            Modifier.fillMaxSize().fadeEdges().elasticColumn(top = false),
            contentPadding = PaddingValues(start = 12.dp, end = 24.dp, bottom = 24.dp),
        ) {
            item(key = "header") {
                ClassicArtistHeader(artist, following, onFollowClick, onPlay, onShuffle)
            }
            overviewBody(artist, false, onTrack, nowPlayingIsrc, accent, onMore, onAlbum, onArtist, onViewAll, onViewAllAlbums)
        }
    }
}

@Composable
private fun ClassicArtistHeader(
    artist: ArtistDetails,
    following: Boolean,
    onFollowClick: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            SubcomposeAsyncImage(
                model = artist.imageUrl,
                contentDescription = artist.name,
                modifier =
                    Modifier
                        .size(112.dp)
                        .shadow(
                            14.dp,
                            CircleShape,
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.26f),
                            spotColor = Color.Black.copy(alpha = 0.26f),
                        ).clip(CircleShape)
                        .thumbnailBorder(CircleShape),
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                loading = { ArtistPlaceholder() },
                error = { ArtistPlaceholder() },
            )
            Column(Modifier.weight(1f)) {
                Text(
                    artist.name,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, lineHeight = 30.sp),
                    color = ink(),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                ArtistMeta(artistMeta(artist), Modifier.padding(top = 8.dp))
            }
        }
        ArtistControls(
            hasSongs = artist.popular.isNotEmpty(),
            following = following,
            onFollowClick = onFollowClick,
            onPlay = onPlay,
            onShuffle = onShuffle,
            modifier = Modifier.padding(top = 18.dp),
        )
    }
}

private fun LazyListScope.overviewBody(
    artist: ArtistDetails,
    wide: Boolean,
    onTrack: (Track) -> Unit,
    nowPlayingIsrc: String?,
    accent: Color,
    onMore: (Track) -> Unit,
    onAlbum: (DiscoverItem) -> Unit,
    onArtist: (String) -> Unit,
    onViewAll: () -> Unit,
    onViewAllAlbums: () -> Unit,
    endPad: Dp = 0.dp,
) {
    item(key = "popular-header") {
        SectionHeader(
            "Popular",
            Modifier.padding(top = 28.dp, bottom = 6.dp, end = endPad),
            action = "View all",
            onAction = onViewAll,
        )
    }
    if (wide) {
        item(key = "popular") {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(end = endPad)) {
                val columns = ((maxWidth + 20.dp) / (380.dp + 20.dp)).toInt().coerceIn(1, 2)
                Column {
                    artist.popular.take(4).chunked(columns).forEach { rowTracks ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            rowTracks.forEach { t ->
                                TrackLine(
                                    t,
                                    isPlaying = t.isrc == nowPlayingIsrc,
                                    accent = accent,
                                    onClick = onTrack,
                                    onMore = onMore,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(columns - rowTracks.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    } else {
        itemsIndexed(artist.popular.take(5), key = { i, t -> "${t.isrc}-$i" }) { _, t ->
            TrackLine(t, isPlaying = t.isrc == nowPlayingIsrc, accent = accent, onClick = onTrack, onMore = onMore)
        }
    }
    if (artist.albums.isNotEmpty()) {
        item(key = "albums") {
            SectionHeader(
                "Albums",
                Modifier.padding(top = 28.dp, bottom = 12.dp, end = endPad),
                action = "View all",
                onAction = onViewAllAlbums,
            )
            LazyRow(
                modifier = Modifier.elasticRow(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(end = endPad),
            ) {
                items(artist.albums.take(8), key = { it.id }) { AlbumCard(it, onAlbum, Modifier.width(if (wide) 190.dp else 150.dp)) }
            }
        }
    }
    if (artist.similar.isNotEmpty()) {
        item(key = "similar") {
            SectionHeader("Similar artists", Modifier.padding(top = 28.dp, bottom = 12.dp, end = endPad))
            LazyRow(
                modifier = Modifier.elasticRow(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(end = endPad),
            ) {
                items(artist.similar, key = { it.id }) { SimilarArtistCard(it, onArtist) }
            }
        }
    }
}

@Composable
private fun TrackList(
    tracks: List<Track>,
    loading: Boolean = false,
    wide: Boolean = false,
    nowPlayingIsrc: String?,
    accent: Color,
    onMore: (Track) -> Unit,
    onTrack: (Track) -> Unit,
) {
    if (tracks.isEmpty() && !loading) {
        Text("Nothing here yet.", color = ink(0.6f), modifier = Modifier.padding(16.dp))
        return
    }
    if (wide) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(380.dp),
            modifier = Modifier.fillMaxSize().fadeEdges().elasticColumn(top = false),
            contentPadding = PaddingValues(start = 12.dp, end = 24.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            itemsIndexed(tracks, key = {
                i,
                t,
                ->
                "${t.isrc}-$i"
            }) { _, t -> TrackLine(t, isPlaying = t.isrc == nowPlayingIsrc, accent = accent, onClick = onTrack, onMore = onMore) }
            if (loading) {
                item(key = "loading", span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ink(), strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize().fadeEdges().elasticColumn(top = false),
        contentPadding = PaddingValues(start = 12.dp, end = 24.dp, bottom = 24.dp),
    ) {
        itemsIndexed(tracks, key = {
            i,
            t,
            ->
            "${t.isrc}-$i"
        }) { _, t -> TrackLine(t, isPlaying = t.isrc == nowPlayingIsrc, accent = accent, onClick = onTrack, onMore = onMore) }
        if (loading) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ink(), strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
private fun AlbumGrid(
    albums: List<DiscoverItem>,
    onAlbum: (DiscoverItem) -> Unit,
    wide: Boolean = false,
) {
    LazyVerticalGrid(
        columns = if (wide) GridCells.Adaptive(170.dp) else GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().fadeEdges().elasticColumn(top = false),
        contentPadding = PaddingValues(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(albums, key = { it.id }) { AlbumCard(it, onAlbum) }
    }
}

@Composable
private fun AlbumCard(
    album: DiscoverItem,
    onClick: (DiscoverItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val albumActions = LocalAlbumActions.current
    Column(
        modifier.fillMaxWidth().pressScale(
            onClick = { onClick(album) },
            scaleDown = 0.97f,
            onLongClick = albumActions?.let { open -> { open(album) } },
        ),
    ) {
        AsyncImage(
            model = remember(album.imageUrl) { squareArtUrl(album.imageUrl, 480) },
            contentDescription = album.title,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ink(0.08f))
                    .thumbnailBorder(RoundedCornerShape(10.dp)),
            contentScale = ContentScale.Crop,
        )
        Text(
            album.title,
            color = ink(),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(album.subtitle, color = ink(0.55f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TrackMoreButton(onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .bounceClickable(focusShape = CircleShape, role = Role.Button, onClickLabel = "More options", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(PhosphorIcons.Bold.DotsThreeVertical, "More options", tint = ink(0.6f), modifier = Modifier.size(24.dp)) }
}

@Composable
private fun SimilarArtistCard(
    artist: DiscoverItem,
    onClick: (String) -> Unit,
) {
    Column(
        Modifier.width(96.dp).pressScale(onClick = { onClick(artist.title) }, scaleDown = 0.96f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ListArt(
            url = remember(artist.imageUrl) { thumbArtUrl(artist.imageUrl, 320) },
            description = artist.title,
            modifier = Modifier.size(96.dp).clip(CircleShape).thumbnailBorder(CircleShape),
        )
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                artist.title,
                color = ink(),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (isVerifiedArtist(artist.followers)) VerifiedBadge(Modifier.padding(start = 4.dp), size = 14.dp)
        }
    }
}

@Composable
private fun AlbumLine(album: DiscoverItem) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ListArt(
            url = remember(album.imageUrl) { thumbArtUrl(album.imageUrl, 160) },
            description = album.title,
            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)).thumbnailBorder(RoundedCornerShape(10.dp)),
        )
        Column(Modifier.padding(horizontal = 14.dp)) {
            Text(album.title, color = ink(), style = MaterialTheme.typography.titleMedium)
            Text(album.subtitle, color = ink(0.6f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private val FullSide = 24.dp

@Composable
private fun FullArtistPage(
    artist: ArtistDetails,
    tabs: List<String>,
    selectedTab: Int,
    onTab: (Int) -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    wide: Boolean,
    onBack: () -> Unit,
    onTrack: (Track, List<Track>) -> Unit,
    onAlbum: (DiscoverItem) -> Unit,
    onSimilarArtist: (String) -> Unit,
    nowPlayingIsrc: String?,
    accent: Color,
    onMore: (Track) -> Unit,
    following: Boolean,
    onFollowClick: () -> Unit,
    nowPlaying: @Composable () -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selectedTab) {
        if (listState.firstVisibleItemIndex >= 1) listState.scrollToItem(1)
    }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                Modifier.fillMaxSize().elasticColumn(top = false),
                state = listState,
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                item(key = "hero") {
                    FullArtistHero(
                        artist = artist,
                        wide = wide,
                        following = following,
                        onFollowClick = onFollowClick,
                        onPlay = onPlay,
                        onShuffle = onShuffle,
                    )
                }
                item(key = "tabs") { FullArtistTabs(tabs, selectedTab, onTab) }
                when (selectedTab) {
                    0 -> {
                        fullOverview(
                            artist = artist,
                            wide = wide,
                            onTrack = { picked -> onTrack(picked, artist.popular) },
                            nowPlayingIsrc = nowPlayingIsrc,
                            accent = accent,
                            onMore = onMore,
                            onAlbum = onAlbum,
                            onSimilarArtist = onSimilarArtist,
                            onViewAll = { onTab(1) },
                            onViewAllAlbums = { onTab(2) },
                        )
                    }

                    1 -> {
                        fullTracks("songs", artist.songs, !artist.songsLoaded, nowPlayingIsrc, accent, onMore) { picked ->
                            onTrack(picked, artist.songs)
                        }
                    }

                    2 -> {
                        fullAlbums(artist.albums, wide, onAlbum)
                    }

                    else -> {
                        fullTracks("latest", artist.latestSongs, !artist.songsLoaded, nowPlayingIsrc, accent, onMore) { picked ->
                            onTrack(picked, artist.latestSongs)
                        }
                    }
                }
            }
            if (wide) {
                Box(
                    Modifier
                        .statusBarsPadding()
                        .padding(start = 10.dp, top = 8.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.32f))
                        .pressScale(onClick = onBack, focusCorner = 999.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(PhosphorIcons.Bold.ArrowLeft, "Back", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            } else {
                Box(
                    Modifier
                        .statusBarsPadding()
                        .padding(start = 10.dp, top = 8.dp)
                        .size(44.dp)
                        .pressScale(onClick = onBack, focusCorner = 999.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(PhosphorIcons.Bold.ArrowLeft, "Back", tint = ink(), modifier = Modifier.size(22.dp))
                }
            }
        }
        nowPlaying()
    }
}

@Composable
private fun FullArtistHero(
    artist: ArtistDetails,
    wide: Boolean,
    following: Boolean,
    onFollowClick: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        if (wide) {
            Box(Modifier.fillMaxWidth().aspectRatio(1.8f)) {
                Box(Modifier.fillMaxSize().meltIntoPage().background(ink(0.08f))) {
                    SubcomposeAsyncImage(
                        model = artist.imageUrl,
                        contentDescription = artist.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        loading = { ArtistPlaceholder() },
                        error = { ArtistPlaceholder() },
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.28f), 0.22f to Color.Transparent),
                        ),
                    )
                }
                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = FullSide, end = FullSide, bottom = 4.dp)) {
                    Text(
                        artist.name,
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                        color = ink(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ArtistMeta(artistMeta(artist), Modifier.padding(top = 6.dp))
                }
            }
            ArtistControls(
                hasSongs = artist.popular.isNotEmpty(),
                following = following,
                onFollowClick = onFollowClick,
                onPlay = onPlay,
                onShuffle = onShuffle,
                modifier = Modifier.padding(start = FullSide, end = FullSide, top = 16.dp, bottom = 4.dp),
                playSize = 56.dp,
            )
        } else {
            Box(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 52.dp, start = 8.dp, end = 8.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).meltIntoPage(from = 0.5f).clip(CircleShape).background(ink(0.08f))) {
                    SubcomposeAsyncImage(
                        model = artist.imageUrl,
                        contentDescription = artist.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        loading = { ArtistPlaceholder() },
                        error = { ArtistPlaceholder() },
                    )
                }
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        artist.name,
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                        color = ink(),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ArtistMeta(artistMeta(artist), Modifier.padding(top = 6.dp), TextAlign.Center)
                }
            }
            ArtistControls(
                hasSongs = artist.popular.isNotEmpty(),
                following = following,
                onFollowClick = onFollowClick,
                onPlay = onPlay,
                onShuffle = onShuffle,
                modifier = Modifier.padding(start = FullSide, end = FullSide, top = 18.dp, bottom = 4.dp),
                playSize = 56.dp,
                centered = true,
            )
        }
    }
}

@Composable
private fun FullArtistTabs(
    tabs: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        LazyRow(
            Modifier.fillMaxWidth().elasticRow(),
            contentPadding = PaddingValues(horizontal = FullSide),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            itemsIndexed(tabs) { index, label ->
                val isSelected = index == selected
                Column(
                    Modifier.pressScale(onClick = { onSelect(index) }, scaleDown = 0.96f).padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        label,
                        color = if (isSelected) ink() else ink(0.5f),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Box(
                        Modifier
                            .padding(top = 6.dp)
                            .height(2.dp)
                            .width(18.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) ink() else Color.Transparent),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(ink(0.08f)))
    }
}

private fun LazyListScope.fullOverview(
    artist: ArtistDetails,
    wide: Boolean,
    onTrack: (Track) -> Unit,
    nowPlayingIsrc: String?,
    accent: Color,
    onMore: (Track) -> Unit,
    onAlbum: (DiscoverItem) -> Unit,
    onSimilarArtist: (String) -> Unit,
    onViewAll: () -> Unit,
    onViewAllAlbums: () -> Unit,
) {
    item(key = "popular-header") {
        SectionHeader("Popular", Modifier.padding(start = FullSide, end = FullSide, top = 20.dp, bottom = 4.dp))
    }
    itemsIndexed(artist.popular.take(5), key = { i, t -> "popular-${t.isrc}-$i" }) { _, t ->
        TrackLine(
            t,
            isPlaying = t.isrc == nowPlayingIsrc,
            accent = accent,
            onClick = onTrack,
            onMore = onMore,
            modifier = Modifier.padding(start = FullSide, end = 12.dp),
            divider = true,
        )
    }
    if (artist.songs.size > 5 || !artist.songsLoaded) {
        item(key = "popular-all") {
            ShowAllButton(
                if (artist.songsLoaded) "Show all ${artist.songs.size} songs" else "Show all songs",
                onViewAll,
                Modifier.padding(start = FullSide, end = FullSide, top = 12.dp),
            )
        }
    }
    if (artist.albums.isNotEmpty()) {
        item(key = "albums-header") {
            SectionHeader("Albums", Modifier.padding(start = FullSide, end = FullSide, top = 28.dp, bottom = 4.dp))
        }
        fullAlbums(artist.albums.take(4), wide, onAlbum)
        if (artist.albums.size > 4) {
            item(key = "albums-all") {
                ShowAllButton(
                    "Show all ${artist.albums.size} albums",
                    onViewAllAlbums,
                    Modifier.padding(start = FullSide, end = FullSide, top = 12.dp),
                )
            }
        }
    }
    if (artist.similar.isNotEmpty()) {
        item(key = "similar-header") {
            SectionHeader("Similar artists", Modifier.padding(start = FullSide, end = FullSide, top = 28.dp, bottom = 12.dp))
        }
        item(key = "similar-row") {
            LazyRow(
                modifier = Modifier.elasticRow(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(horizontal = FullSide),
            ) {
                items(artist.similar, key = { it.id }) { SimilarArtistCard(it, onSimilarArtist) }
            }
        }
    }
}

private fun LazyListScope.fullTracks(
    prefix: String,
    tracks: List<Track>,
    loading: Boolean,
    nowPlayingIsrc: String?,
    accent: Color,
    onMore: (Track) -> Unit,
    onTrack: (Track) -> Unit,
) {
    if (tracks.isEmpty() && !loading) {
        item(key = "$prefix-empty") {
            Text("Nothing here yet.", color = ink(0.6f), modifier = Modifier.padding(FullSide))
        }
    }
    itemsIndexed(tracks, key = { i, t -> "$prefix-${t.isrc}-$i" }) { _, t ->
        TrackLine(
            t,
            isPlaying = t.isrc == nowPlayingIsrc,
            accent = accent,
            onClick = onTrack,
            onMore = onMore,
            modifier = Modifier.padding(start = FullSide, end = 12.dp),
            divider = true,
        )
    }
    if (loading) {
        item(key = "$prefix-loading") {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ink(), strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            }
        }
    }
}

private fun LazyListScope.fullAlbums(
    albums: List<DiscoverItem>,
    wide: Boolean,
    onAlbum: (DiscoverItem) -> Unit,
) {
    if (albums.isEmpty()) {
        item(key = "albums-empty") {
            Text("Nothing here yet.", color = ink(0.6f), modifier = Modifier.padding(FullSide))
        }
        return
    }
    val columns = if (wide) 4 else 2
    itemsIndexed(albums.chunked(columns), key = { i, _ -> "albums-grid-$i" }) { _, rowAlbums ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = FullSide, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            rowAlbums.forEach { AlbumCard(it, onAlbum, Modifier.weight(1f)) }
            repeat(columns - rowAlbums.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private const val SHOWCASE_COVER_FRACTION = 0.74f
private const val SHOWCASE_ALBUM_CAROUSEL = 8
private const val SHOWCASE_SONG_PREVIEW = 5

@Composable
private fun ShowcaseArtistPage(
    artist: ArtistDetails,
    wide: Boolean,
    onBack: () -> Unit,
    onTrack: (Track, List<Track>) -> Unit,
    onAlbum: (DiscoverItem) -> Unit,
    onSimilarArtist: (String) -> Unit,
    nowPlayingIsrc: String?,
    accent: Color,
    onMore: (Track) -> Unit,
    following: Boolean,
    onFollowClick: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    nowPlaying: @Composable () -> Unit,
) {
    var panel by androidx.compose.runtime.saveable
        .rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    BackHandler(enabled = panel != 0) { panel = 0 }
    val listState = rememberLazyListState()
    LaunchedEffect(panel) { listState.scrollToItem(0) }
    val songs = artist.popular.take(SHOWCASE_SONG_PREVIEW)
    val latest = artist.latestSongs.take(3)

    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                Modifier.widthIn(max = 760.dp).fillMaxSize().elasticColumn(top = false),
                state = listState,
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                if (panel == 0) {
                    item(key = "header") {
                        ShowcaseHeader(artist, following, onFollowClick, onPlay, onShuffle, accent)
                    }

                    if (artist.albums.isNotEmpty()) {
                        item(key = "albums-header") {
                            SectionHeader(
                                "Albums",
                                Modifier.padding(start = FullSide, end = FullSide, top = 32.dp),
                                action = if (artist.albums.size > 2) "Show all" else null,
                                onAction = { panel = 2 },
                            )
                        }
                        item(key = "albums-covers") {
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val cover = (maxWidth * SHOWCASE_COVER_FRACTION).coerceAtMost(300.dp)
                                val coversState = rememberLazyListState()
                                LazyRow(
                                    modifier = Modifier.elasticRow(),
                                    state = coversState,
                                    flingBehavior = rememberSnapFlingBehavior(coversState),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    contentPadding = PaddingValues(start = FullSide, end = FullSide, top = 14.dp, bottom = 14.dp),
                                ) {
                                    items(artist.albums.take(SHOWCASE_ALBUM_CAROUSEL), key = { it.id }) { BigAlbumCover(it, cover, onAlbum) }
                                }
                            }
                        }
                    }

                    item(key = "songs-header") {
                        SectionHeader("Popular", Modifier.padding(start = FullSide, end = FullSide, top = 24.dp, bottom = 12.dp))
                    }
                    itemsIndexed(songs, key = { i, t -> "songs-${t.isrc}-$i" }) { i, t ->
                        TableTrackRow(
                            number = i + 1,
                            first = i == 0,
                            last = i == songs.lastIndex,
                            track = t,
                            isPlaying = t.isrc == nowPlayingIsrc,
                            accent = accent,
                            onClick = { picked -> onTrack(picked, artist.popular) },
                            onMore = onMore,
                            modifier = Modifier.padding(horizontal = FullSide),
                        )
                    }
                    if (artist.songs.size > SHOWCASE_SONG_PREVIEW || !artist.songsLoaded) {
                        item(key = "songs-all") {
                            ShowAllButton(
                                if (artist.songsLoaded) "Show all ${artist.songs.size} songs" else "Show all songs",
                                { panel = 1 },
                                Modifier.padding(start = FullSide, end = FullSide, top = 12.dp),
                            )
                        }
                    }

                    if (latest.isNotEmpty()) {
                        item(key = "latest-header") {
                            SectionHeader("Latest", Modifier.padding(start = FullSide, end = FullSide, top = 24.dp, bottom = 12.dp))
                        }
                        itemsIndexed(latest, key = { i, t -> "latest-${t.isrc}-$i" }) { i, t ->
                            TableTrackRow(
                                number = i + 1,
                                first = i == 0,
                                last = i == latest.lastIndex,
                                track = t,
                                isPlaying = t.isrc == nowPlayingIsrc,
                                accent = accent,
                                onClick = { picked -> onTrack(picked, artist.latestSongs) },
                                onMore = onMore,
                                modifier = Modifier.padding(horizontal = FullSide),
                            )
                        }
                    }

                    if (artist.similar.isNotEmpty()) {
                        item(key = "similar-header") {
                            SectionHeader("Similar artists", Modifier.padding(start = FullSide, end = FullSide, top = 28.dp, bottom = 12.dp))
                        }
                        item(key = "similar-row") {
                            LazyRow(
                                modifier = Modifier.elasticRow(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(horizontal = FullSide),
                            ) {
                                items(artist.similar, key = { it.id }) { SimilarArtistCard(it, onSimilarArtist) }
                            }
                        }
                    }
                } else {
                    item(key = "panel-header") {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(top = 60.dp, start = FullSide, end = FullSide, bottom = 12.dp),
                        ) {
                            Text(
                                if (panel == 1) "Songs" else "Albums",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = ink(),
                            )
                            ArtistMeta(artist.name, Modifier.padding(top = 4.dp))
                        }
                    }
                    if (panel == 1) {
                        itemsIndexed(artist.songs, key = { i, t -> "all-songs-${t.isrc}-$i" }) { i, t ->
                            TableTrackRow(
                                number = i + 1,
                                first = i == 0,
                                last = i == artist.songs.lastIndex,
                                track = t,
                                isPlaying = t.isrc == nowPlayingIsrc,
                                accent = accent,
                                onClick = { picked -> onTrack(picked, artist.songs) },
                                onMore = onMore,
                                modifier = Modifier.padding(horizontal = FullSide),
                            )
                        }
                        if (!artist.songsLoaded) {
                            item(key = "all-songs-loading") {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = ink(), strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                                }
                            }
                        }
                    } else {
                        showcaseAlbumGrid("all-albums", artist.albums, onAlbum)
                    }
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 10.dp, top = 14.dp)
                    .size(44.dp)
                    .pressScale(onClick = { if (panel != 0) panel = 0 else onBack() }),
                contentAlignment = Alignment.Center,
            ) {
                Icon(PhosphorIcons.Bold.ArrowLeft, "Back", tint = ink(), modifier = Modifier.size(22.dp))
            }
        }
        nowPlaying()
    }
}

private fun LazyListScope.showcaseAlbumGrid(
    prefix: String,
    albums: List<DiscoverItem>,
    onAlbum: (DiscoverItem) -> Unit,
) {
    itemsIndexed(albums.chunked(2), key = { i, _ -> "$prefix-$i" }) { _, pair ->
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = FullSide, vertical = 10.dp)) {
            val cover = (maxWidth - 16.dp) / 2
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                pair.forEach { BigAlbumCover(it, cover, onAlbum) }
            }
        }
    }
}

@Composable
private fun ShowcaseHeader(
    artist: ArtistDetails,
    following: Boolean,
    onFollowClick: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    accent: Color,
) {
    Column(
        Modifier.fillMaxWidth().statusBarsPadding().padding(top = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SubcomposeAsyncImage(
            model = artist.imageUrl,
            contentDescription = artist.name,
            modifier =
                Modifier
                    .size(132.dp)
                    .shadow(
                        18.dp,
                        CircleShape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.22f),
                        spotColor = Color.Black.copy(alpha = 0.30f),
                    ).clip(CircleShape)
                    .thumbnailBorder(CircleShape),
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            loading = { ArtistPlaceholder() },
            error = { ArtistPlaceholder() },
        )
        Text(
            artist.name,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = ink(),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 28.dp).padding(top = 20.dp),
        )
        ArtistMeta(artistMeta(artist), Modifier.padding(top = 6.dp), TextAlign.Center)
        Row(
            Modifier
                .padding(top = 18.dp)
                .clip(RoundedCornerShape(50))
                .background(ink(0.07f))
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (artist.popular.isNotEmpty()) {
                DeckButton(PhosphorIcons.Bold.Shuffle, "Shuffle", 44.dp, filled = false, onClick = onShuffle)
                DeckButton(PhosphorIcons.Fill.Play, "Play", 52.dp, filled = true, onClick = onPlay)
            }
            DeckButton(
                if (following) PhosphorIcons.Bold.Check else PhosphorIcons.Bold.Plus,
                if (following) "Following" else "Follow",
                44.dp,
                filled = false,
                onClick = onFollowClick,
                tint = if (following) accent else null,
            )
        }
    }
}

@Composable
private fun BigAlbumCover(
    album: DiscoverItem,
    size: Dp,
    onClick: (DiscoverItem) -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val albumActions = LocalAlbumActions.current
    Column(
        Modifier.width(size).pressScale(
            onClick = { onClick(album) },
            scaleDown = 0.97f,
            onLongClick = albumActions?.let { open -> { open(album) } },
        ),
    ) {
        AsyncImage(
            model = remember(album.imageUrl) { squareArtUrl(album.imageUrl, 800) },
            contentDescription = album.title,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .shadow(
                        elevation = 14.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.14f),
                        spotColor = Color.Black.copy(alpha = 0.24f),
                    ).clip(shape)
                    .background(ink(0.08f))
                    .thumbnailBorder(shape),
            contentScale = ContentScale.Crop,
        )
        Text(
            album.title,
            color = ink(),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 12.dp, start = 4.dp),
        )
        Text(
            album.subtitle,
            color = ink(0.55f),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun ArtistPlaceholder() {
    ArtPlaceholder()
}

@Composable
private fun ListArt(
    url: String?,
    description: String?,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        ArtistPlaceholder()
        AsyncImage(
            model = url?.takeIf { it.isNotBlank() },
            contentDescription = description,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    }
}

private fun artistMeta(artist: ArtistDetails): String =
    buildList {
        if (artist.albums.isNotEmpty()) add(if (artist.albums.size == 1) "1 album" else "${artist.albums.size} albums")
        val songs = if (artist.songsLoaded) artist.songs.size else 0
        if (songs > 0) add(if (songs == 1) "1 song" else "$songs songs")
    }.joinToString("  \u00B7  ")

@Composable
private fun ArtistMeta(
    text: String,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
) {
    if (text.isEmpty()) return
    Text(
        text,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp, fontFeatureSettings = "tnum"),
        color = ink(0.55f),
        textAlign = textAlign,
        modifier = modifier,
    )
}

@Composable
private fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = ink(),
            modifier = Modifier.weight(1f),
        )
        if (action != null) {
            Text(
                action,
                style = MaterialTheme.typography.labelLarge,
                color = ink(0.55f),
                modifier = Modifier.pressScale(onClick = onAction).padding(vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun ArtistCircle(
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
private fun ArtistControls(
    hasSongs: Boolean,
    following: Boolean,
    onFollowClick: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    playSize: Dp = 52.dp,
    playModifier: Modifier = Modifier,
    centered: Boolean = false,
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasSongs) {
            ArtistCircle(PhosphorIcons.Fill.Play, "Play", playSize, filled = true, onClick = onPlay, modifier = playModifier)
            Spacer(Modifier.width(10.dp))
            ArtistCircle(PhosphorIcons.Bold.Shuffle, "Shuffle", playSize - 8.dp, filled = false, onClick = onShuffle)
        }
        if (centered) Spacer(Modifier.width(10.dp)) else Spacer(Modifier.weight(1f))
        FollowButton(following, onFollowClick)
    }
}

@Composable
private fun DeckButton(
    icon: ImageVector,
    description: String,
    size: Dp,
    filled: Boolean,
    onClick: () -> Unit,
    tint: Color? = null,
) {
    val isLight = LocalCoverPalette.current.isLight
    val glyph = tint ?: if (filled) (if (isLight) Color.White else Color.Black) else ink(0.85f)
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

@Composable
private fun TrackTexts(
    track: Track,
    isPlaying: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    bars: Boolean = true,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isPlaying && bars) NowPlayingBars(color = accent, modifier = Modifier.padding(end = 8.dp))
            ExplicitMark(track.isExplicit, ink(0.6f))
            Text(
                track.title,
                color = if (isPlaying) accent else ink(),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        Text(
            track.album ?: track.artist,
            color = ink(0.55f),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TrackLine(
    track: Track,
    isPlaying: Boolean,
    accent: Color,
    onClick: (Track) -> Unit,
    onMore: (Track) -> Unit,
    modifier: Modifier = Modifier,
    divider: Boolean = false,
) {
    val line = ink(0.08f)
    Row(
        modifier
            .fillMaxWidth()
            .pressScale(onClick = { onClick(track) }, scaleDown = 0.98f)
            .then(
                if (divider) {
                    Modifier.drawBehind {
                        drawLine(line, Offset(68.dp.toPx(), size.height), Offset(size.width, size.height), 1.dp.toPx())
                    }
                } else {
                    Modifier
                },
            ).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = remember(track.albumArtUrl) { squareArtUrl(track.albumArtUrl, 200) },
            contentDescription = null,
            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(8.dp)).background(ink(0.08f)).thumbnailBorder(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop,
        )
        TrackTexts(track, isPlaying, accent, Modifier.weight(1f).padding(horizontal = 14.dp))
        TrackMoreButton { onMore(track) }
    }
}

@Composable
private fun TableTrackRow(
    number: Int,
    first: Boolean,
    last: Boolean,
    track: Track,
    isPlaying: Boolean,
    accent: Color,
    onClick: (Track) -> Unit,
    onMore: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val outer = 18.dp
    val inner = 4.dp
    val shape =
        RoundedCornerShape(
            topStart = if (first) outer else inner,
            topEnd = if (first) outer else inner,
            bottomStart = if (last) outer else inner,
            bottomEnd = if (last) outer else inner,
        )
    Row(
        modifier
            .fillMaxWidth()
            .padding(bottom = if (last) 0.dp else 2.dp)
            .pressScale(onClick = { onClick(track) }, scaleDown = 0.985f)
            .clip(shape)
            .background(if (isPlaying) accent.copy(alpha = 0.14f) else ink(0.05f))
            .padding(start = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
            if (isPlaying) {
                NowPlayingBars(color = accent)
            } else {
                Text("$number", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = ink(0.4f))
            }
        }
        AsyncImage(
            model = remember(track.albumArtUrl) { squareArtUrl(track.albumArtUrl, 160) },
            contentDescription = null,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(ink(0.08f)).thumbnailBorder(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop,
        )
        TrackTexts(track, isPlaying, accent, Modifier.weight(1f).padding(horizontal = 12.dp), bars = false)
        TrackMoreButton { onMore(track) }
    }
}

@Composable
private fun FollowButton(
    following: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .clip(shape)
            .then(if (following) Modifier.background(ink(0.12f), shape) else Modifier.border(1.dp, ink(0.35f), shape))
            .pressScale(onClick = onClick, scaleDown = 0.96f, focusCorner = 22.dp)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (following) "Following" else "Follow",
            color = ink(),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        )
    }
}

@Composable
private fun ShowAllButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .fillMaxWidth()
            .pressScale(onClick = onClick, scaleDown = 0.98f, focusCorner = 16.dp)
            .clip(shape)
            .background(ink(0.07f))
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = ink())
        Icon(PhosphorIcons.Bold.ArrowRight, null, tint = ink(0.6f), modifier = Modifier.padding(start = 8.dp).size(16.dp))
    }
}
