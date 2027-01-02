package com.gamut.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Regular
import com.adamglin.phosphoricons.regular.User
import com.gamut.core.designsystem.AcrylicHost
import com.gamut.core.designsystem.ArtImage
import com.gamut.core.designsystem.ArtistPickerSheet
import com.gamut.core.designsystem.CoverTheme
import com.gamut.core.designsystem.ExplicitMark
import com.gamut.core.designsystem.GamutBottomBarTabsHeight
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.LocalAcrylicState
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.NoticeKind
import com.gamut.core.designsystem.NowPlayingBars
import com.gamut.core.designsystem.ProfileAvatar
import com.gamut.core.designsystem.ShareSheet
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.TrackRowSkeleton
import com.gamut.core.designsystem.acrylicSource
import com.gamut.core.designsystem.adaptiveGutter
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.collectIsPulsedAsState
import com.gamut.core.designsystem.elasticColumn
import com.gamut.core.designsystem.focusRing
import com.gamut.core.designsystem.gliding
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.isLargeWideLayout
import com.gamut.core.designsystem.trackArtSize
import com.gamut.core.designsystem.wideGutter
import com.gamut.core.designsystem.pressScale
import com.gamut.core.designsystem.splitArtists
import com.gamut.core.designsystem.thumbArtUrl
import com.gamut.core.designsystem.thumbnailBorder
import com.gamut.core.model.Track
import com.gamut.core.model.TrackSource
import com.gamut.core.model.isVideo
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

internal val HeaderButton = 44.dp
internal val HeaderIcon = 27.dp

private val HeaderCircle = HeaderIcon * (29.992f / 32f) + 2.dp

private val GuestProfileIcon = HeaderIcon * (29.992f / 32f) * (24f / 20f)

internal val TextPrimary: Color
    @Composable @ReadOnlyComposable
    get() = ink()
internal val TextSecondary: Color
    @Composable @ReadOnlyComposable
    get() = ink(0.6f)
internal val TextTertiary: Color
    @Composable @ReadOnlyComposable
    get() = ink(0.4f)

internal val CardShapeLarge = RoundedCornerShape(22.dp)
internal val RowShape = RoundedCornerShape(16.dp)
internal val ThumbShape = RoundedCornerShape(10.dp)

private const val FILTER_ALL = 0
private const val SONG_MISSING = "Couldn\u2019t find that song right now."
private const val FILTER_CATALOG = 1
private const val FILTER_YOUTUBE = 2

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    resolvingIsrc: String?,
    onTrackSelected: (Track, List<Track>) -> Unit,
    onArtistSelected: (Long) -> Unit,
    onAlbumSelected: (DiscoverItem) -> Unit,
    onShazam: () -> Unit,
    onProfile: () -> Unit = {},
    profileName: String? = null,
    profileSeed: String? = null,
    profileImage: Any? = null,
    profileModifier: Modifier = Modifier,
    headerExtra: @Composable () -> Unit = {},
    onTrackMore: (Track) -> Unit = {},
    nowPlayingIsrc: String? = null,
    onTrackArtist: (Track) -> Unit = {},
    favoriteIsrcs: Set<String> = emptySet(),
    onToggleFavorite: (Track) -> Unit = {},
    playlists: List<TrackPlaylistOption> = emptyList(),
    onAddToPlaylist: (Track, String) -> Unit = { _, _ -> },
    barHeight: Dp,
    focusSearchTick: Int = 0,
    recentTracks: List<Track> = emptyList(),
    backEnabled: Boolean = false,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val discover by viewModel.discover.collectAsStateWithLifecycle()
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    val pages by viewModel.pages.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val sentQuery by viewModel.sentQuery.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val yourArtists by viewModel.yourArtists.collectAsStateWithLifecycle()
    val preview by viewModel.preview.collectAsStateWithLifecycle()
    val stationLoading by viewModel.stationLoading.collectAsStateWithLifecycle()
    val notifier = com.gamut.core.designsystem.LocalNotifier.current
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { viewModel.stopPreview() } }

    val palette = LocalCoverPalette.current

    CoverTheme(palette) {
        AlbumActionsHost(
            loadTracks = viewModel::albumTracks,
            favoriteIsrcs = favoriteIsrcs,
            onToggleFavorite = onToggleFavorite,
            playlists = playlists,
            onAddToPlaylist = onAddToPlaylist,
            onPlay = onTrackSelected,
        ) {
        val accent = MaterialTheme.colorScheme.primary
        val showingDiscover = state.tracks.isEmpty() && state.query.isBlank()
        val browseList = rememberLazyListState()
        val recentsList = rememberLazyListState()
        val suggestionList = rememberLazyListState()
        val resultList = rememberLazyListState()
        val chartsListState = rememberLazyListState()
        var discoverTab by rememberSaveable { mutableIntStateOf(0) }
        var chartExpanded by rememberSaveable { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val openArtistItem: (DiscoverItem) -> Unit = { item -> scope.launch { viewModel.artistIdFor(item)?.let(onArtistSelected) } }
        val openStation: (DiscoverItem) -> Unit = { item ->
            viewModel.playStation(
                item,
                onReady = { first, queue -> onTrackSelected(first, queue) },
                onFailed = {
                    notifier.show(
                        "Couldn\u2019t start that station. Check your connection and try again.",
                        com.gamut.core.designsystem.NoticeKind.Warning,
                    )
                },
            )
        }
        var filter by rememberSaveable { mutableIntStateOf(FILTER_ALL) }
        val searchFocus = remember { FocusRequester() }
        var actionsTrack by remember { mutableStateOf<Track?>(null) }
        var stationActions by remember { mutableStateOf<DiscoverItem?>(null) }
        var stationPicker by remember { mutableStateOf<DiscoverItem?>(null) }
        var stationBusy by remember { mutableStateOf(false) }
        var savedTrack by remember { mutableStateOf<Track?>(null) }
        var shareTrack by remember { mutableStateOf<Track?>(null) }
        var pickerTrack by remember { mutableStateOf<Track?>(null) }
        var artistPickTrack by remember { mutableStateOf<Track?>(null) }
        val keyboard = LocalSoftwareKeyboardController.current
        val haptic = LocalHapticFeedback.current
        var fieldFocused by remember { mutableStateOf(false) }
        val submit: (String) -> Unit = { q ->
            viewModel.submit(q)
            keyboard?.hide()
        }
        val recentItems = remember(history) { history.take(HistoryLog.SHOWN) }
        LaunchedEffect(fieldFocused) { if (fieldFocused) viewModel.refreshYourArtists() }
        val trendingSearches =
            remember(discover.tabs) {
                discover.tabs
                    .firstOrNull()
                    ?.items
                    .orEmpty()
                    .filter { it.track != null }
                    .take(TRENDING_ROWS)
            }
        val focusManager = LocalFocusManager.current
        BackHandler(enabled = backEnabled && (!showingDiscover || fieldFocused)) {
            keyboard?.hide()
            focusManager.clearFocus()
            viewModel.updateQuery("")
        }
        LaunchedEffect(recentTracks.isEmpty()) {
            if (browseList.firstVisibleItemIndex <= 1) browseList.scrollToItem(0)
        }
        val showingRecents =
            showingDiscover && fieldFocused && (recentItems.isNotEmpty() || yourArtists.isNotEmpty() || trendingSearches.isNotEmpty())
        val suggestionPage =
            suggestions.page.takeIf {
                suggestions.typed.isNotBlank() && state.query.isNotBlank() && sentQuery != state.query && !it.isEmpty
            }
        val correction = suggestions.correction?.takeIf { suggestions.typed == state.query }
        val searching = fieldFocused || state.query.isNotBlank()
        LaunchedEffect(focusSearchTick) {
            if (focusSearchTick > 0) {
                delay(280)
                browseList.scrollToItem(0)
                runCatching { searchFocus.requestFocus() }
                keyboard?.show()
            }
        }
        val hideKeyboardOnUserScroll =
            remember(keyboard) {
                object : NestedScrollConnection {
                    override fun onPreScroll(
                        available: Offset,
                        source: NestedScrollSource,
                    ): Offset {
                        if (source == NestedScrollSource.UserInput && available.y != 0f) keyboard?.hide()
                        return Offset.Zero
                    }
                }
            }
        var lastQuery by remember { mutableStateOf(state.query) }
        LaunchedEffect(state.query) {
            if (state.query != lastQuery) {
                lastQuery = state.query
                suggestionList.scrollToItem(0)
                resultList.scrollToItem(0)
            }
        }
        LaunchedEffect(state.query) { filter = FILTER_ALL }

        var settled by remember { mutableStateOf(false) }
        LaunchedEffect(state.query, state.isLoading, state.tracks.isEmpty()) {
            settled = false
            if (!state.isLoading) {
                delay(400)
                settled = true
            }
        }

        val hasYoutube = state.tracks.any { it.source == TrackSource.YOUTUBE }
        val activeFilter = if (hasYoutube) filter else FILTER_ALL
        val visibleTracks =
            remember(state.tracks, activeFilter) {
                when (activeFilter) {
                    FILTER_CATALOG -> state.tracks.filter { it.source != TrackSource.YOUTUBE }
                    FILTER_YOUTUBE -> state.tracks.filter { it.source == TrackSource.YOUTUBE }
                    else -> state.tracks
                }
            }

        val allSongs =
            remember(visibleTracks, pages.songs.items, activeFilter) {
                val more =
                    pages.songs.items.filter {
                        when (activeFilter) {
                            FILTER_CATALOG -> it.source != TrackSource.YOUTUBE
                            FILTER_YOUTUBE -> it.source == TrackSource.YOUTUBE
                            else -> true
                        }
                    }
                if (more.isEmpty()) visibleTracks else visibleTracks + more
            }
        val resultTabs = remember(overview.intent) { tabsFor(overview.intent) }
        var pickedScope by remember(overview.intent.scope) { mutableStateOf<SearchScope?>(null) }
        val activeScope = (pickedScope ?: overview.intent.scope).takeIf { it in resultTabs } ?: SearchScope.TOP
        LaunchedEffect(activeScope) { resultList.scrollToItem(0) }

        val wide = isLargeWideLayout()
        val gutter = if (wide) wideGutter() else adaptiveGutter()
        val now = remember(suggestions.typed) { System.currentTimeMillis() }
        val openArtistNamed: (String) -> Unit = { name -> onTrackArtist(Track(isrc = "", title = "", artist = name, durationMs = 0L)) }
        val watch: (Track, List<Track>) -> Unit = { track, queue ->
            viewModel.stopPreview()
            onTrackSelected(track, queue)
        }
        val openSuggestion: (Suggestion) -> Unit = { s ->
            if (s !is Suggestion.Text) viewModel.remember(s)
            keyboard?.hide()
            when (s) {
                is Suggestion.Text -> submit(s.text)

                is Suggestion.Tag -> submit(s.query)

                is Suggestion.Artist -> openArtistNamed(s.name)

                is Suggestion.Song ->
                    viewModel.playSuggestedSong(
                        s,
                        onReady = { first, queue -> onTrackSelected(first, queue) },
                        onFailed = { submit(s.searchText) },
                    )

                is Suggestion.Album ->
                    if (s.albumId > 0) {
                        onAlbumSelected(
                            DiscoverItem(
                                id = FeedRepository.DEEZER_ALBUM_PREFIX + s.albumId,
                                title = s.title,
                                subtitle = s.artist,
                                imageUrl = s.imageUrl.orEmpty(),
                            ),
                        )
                    } else {
                        submit(s.searchText)
                    }

                is Suggestion.Video -> {
                    val shelf = (listOf(s) + suggestions.page.videos).distinctBy { it.videoId }
                    val queue = shelf.map { videoTrack(it.videoId, it.title, it.artist) }
                    watch(queue.first(), queue)
                }
            }
        }
        val findSong: (Suggestion.Song, (Track) -> Unit) -> Unit = { song, found ->
            keyboard?.hide()
            viewModel.playSuggestedSong(song, onReady = { t, _ -> found(t) }, onFailed = { notifier.show(SONG_MISSING, NoticeKind.Warning) })
        }
        val leadActions: (Suggestion) -> List<LeadAction> = { s ->
            val add: (Suggestion.Song) -> LeadAction = { song ->
                LeadAction(TablerIcons.ListPlus, "Playlist") { findSong(song) { pickerTrack = it } }
            }
            when (s) {
                is Suggestion.Song -> listOf(LeadAction(TablerIcons.Play, "Play") { openSuggestion(s) }, add(s))

                is Suggestion.Video ->
                    listOf(
                        LeadAction(TablerIcons.Play, "Play") { openSuggestion(s) },
                        LeadAction(TablerIcons.ListPlus, "Playlist") {
                            keyboard?.hide()
                            pickerTrack = videoTrack(s.videoId, s.title, s.artist)
                        },
                    )

                is Suggestion.Artist ->
                    listOf(
                        LeadAction(TablerIcons.Play, "Play") {
                            viewModel.remember(s)
                            keyboard?.hide()
                            viewModel.playArtist(s.name, onTrackSelected) { openArtistNamed(s.name) }
                        },
                        LeadAction(TablerIcons.User, "View artist") { openSuggestion(s) },
                    )

                is Suggestion.Album -> listOf(LeadAction(TablerIcons.Vinyl, "Open album") { openSuggestion(s) })

                is Suggestion.Text, is Suggestion.Tag -> emptyList()
            }
        }
        val leadMore: (Suggestion) -> (() -> Unit)? = { s ->
            when (s) {
                is Suggestion.Song -> {
                    { findSong(s) { actionsTrack = it } }
                }

                is Suggestion.Video -> {
                    {
                        keyboard?.hide()
                        actionsTrack = videoTrack(s.videoId, s.title, s.artist)
                    }
                }

                else -> null
            }
        }
        val tabsHeight =
            if (wide) 0.dp else GamutBottomBarTabsHeight + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val stripHeight = maxOf(0.dp, barHeight - tabsHeight)
        var headerHeightPx by remember { mutableIntStateOf(0) }

        val remoteControlled = com.gamut.core.designsystem.isTv() || LocalInputModeManager.current.inputMode == InputMode.Keyboard
        val header: @Composable (Modifier) -> Unit = { m ->
            Column(m.fillMaxWidth().onSizeChanged { headerHeightPx = it.height }.statusBarsPadding()) {
                AnimatedVisibility(visible = !searching || remoteControlled, enter = GamutMotion.expandIn, exit = GamutMotion.collapseOut) {
                    Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Discover",
                                style = MaterialTheme.typography.displayLarge,
                                color = TextPrimary,
                            )
                        }
                        if (showingDiscover && LocalInputModeManager.current.inputMode == InputMode.Keyboard) {
                            Box(
                                Modifier.size(HeaderButton).pressScale(onClick = { viewModel.refreshDiscover() }).semantics {
                                    contentDescription =
                                        "Refresh Discover"
                                },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(TablerIcons.Refresh, null, tint = ink(0.9f), modifier = Modifier.size(HeaderIcon))
                            }
                        }
                        headerExtra()
                        Box(
                            Modifier.size(HeaderButton).pressScale(onClick = onShazam, scaleDown = 0.92f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(com.gamut.core.designsystem.R.drawable.ic_shazam),
                                "Identify a song",
                                tint = ink(0.9f),
                                modifier = Modifier.size(HeaderIcon),
                            )
                        }
                        Box(
                            Modifier.size(HeaderButton).then(profileModifier).pressScale(onClick = onProfile).semantics {
                                contentDescription =
                                    "Profile"
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (profileSeed == null && profileImage == null) {
                                Icon(
                                    Icons.Rounded.AccountCircle,
                                    null,
                                    tint = ink(0.9f),
                                    modifier = Modifier.size(GuestProfileIcon),
                                )
                            } else {
                                ProfileAvatar(
                                    name = profileName,
                                    seed = profileSeed,
                                    size = HeaderCircle,
                                    guestIcon = PhosphorIcons.Regular.User,
                                    image = profileImage,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                SearchField(
                    query = state.query,
                    onQueryChange = viewModel::updateQuery,
                    accent = accent,
                    focusRequester = searchFocus,
                    onFocusChange = { fieldFocused = it },
                    onSubmit = { submit(state.query) },
                    armTick = focusSearchTick,
                )
                Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp).height(2.dp)) {
                    if (state.isLoading && state.tracks.isNotEmpty()) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            color = accent,
                            trackColor = Color.Transparent,
                        )
                    }
                }
            }
        }

        val tvLayout = com.gamut.core.designsystem.isTv()
        val refresh =
            rememberSlingshotRefresh(
                enabled = showingDiscover && !showingRecents && !tvLayout,
                onRefresh = { viewModel.refreshDiscover() },
            )

        AcrylicHost(Modifier.fillMaxSize(), state = LocalAcrylicState.current ?: remember { HazeState() }) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(bottom = tabsHeight)
                    .acrylicSource()
                    .then(if (tvLayout) Modifier else Modifier.nestedScroll(refresh.connection))
                    .nestedScroll(hideKeyboardOnUserScroll),
            ) {
                val resultsAlpha by animateFloatAsState(if (state.isLoading) 0.55f else 1f, tween(150), label = "results-alpha")
                val resultCell: @Composable (Track) -> Unit = { track ->
                    Box(Modifier.padding(horizontal = 12.dp).graphicsLayer { alpha = resultsAlpha }) {
                        val isFav = track.isrc in favoriteIsrcs
                        TrackResultRow(
                            track = track,
                            query = state.query,
                            isResolving = resolvingIsrc == track.isrc,
                            isPlaying = track.isrc == nowPlayingIsrc,
                            isFavorite = isFav,
                            accent = accent,
                            onMore = { actionsTrack = track },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                actionsTrack = track
                            },
                            onAdd = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleFavorite(track)
                                if (!isFav) savedTrack = track
                            },
                            isPreviewing = preview.key == track.isrc,
                            previewLoading = preview.key == track.isrc && preview.loading,
                            onPreview = if (track.previewUrl != null) ({ viewModel.togglePreview(track) }) else null,
                            onTrackSelected = { picked ->
                                viewModel.stopPreview()
                                viewModel.remember(picked.toSuggestion())
                                onTrackSelected(picked, allSongs)
                            },
                        )
                    }
                }
                Column(Modifier.fillMaxSize()) {
                    header(Modifier.padding(horizontal = gutter + DiscoverInset))

                    if (wide && showingDiscover && !showingRecents) {
                        Row(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = gutter)
                                .offset { IntOffset(0, refresh.pull.coerceAtLeast(0f).roundToInt()) },
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LazyColumn(
                                Modifier.weight(1.1f).fillMaxHeight().elasticColumn(top = false),
                                state = browseList,
                                contentPadding =
                                    PaddingValues(
                                        bottom =
                                            stripHeight + 32.dp,
                                    ),
                            ) {
                                if (recentTracks.isNotEmpty()) {
                                    item(key = "recently-played") { RecentlyPlayedRow(recentTracks, onTrackSelected) }
                                }
                                discoverFeaturedItems(
                                    state = discover,
                                    onTrackClick = onTrackSelected,
                                    nowPlayingIsrc = nowPlayingIsrc,
                                    onArtistClick = onArtistSelected,
                                    onAlbumClick = onAlbumSelected,
                                    onRetry = { viewModel.refreshDiscover() },
                                    onMoreClick = { actionsTrack = it },
                                    onArtistItemClick = openArtistItem,
                                    onStationClick = openStation,
                                    stationLoadingId = stationLoading,
                                    onStationLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        stationActions = it
                                    },
                                )
                                discoverFeedItems(
                                    state = discover,
                                    onTrackClick = onTrackSelected,
                                    onMoreClick = { actionsTrack = it },
                                    nowPlayingIsrc = nowPlayingIsrc,
                                    onArtistItemClick = openArtistItem,
                                    onAlbumClick = onAlbumSelected,
                                    onLoadMore = { viewModel.loadMoreFeed() },
                                )
                            }
                            LazyColumn(
                                Modifier.weight(1f).fillMaxHeight().elasticColumn(top = false),
                                state = chartsListState,
                                contentPadding =
                                    PaddingValues(
                                        bottom =
                                            stripHeight + 32.dp,
                                    ),
                            ) {
                                discoverChartItems(
                                    state = discover,
                                    selectedTab = discoverTab,
                                    onSelectTab = {
                                        discoverTab = it
                                        chartExpanded = false
                                    },
                                    onTrackClick = onTrackSelected,
                                    onMoreClick = { actionsTrack = it },
                                    nowPlayingIsrc = nowPlayingIsrc,
                                    onAlbumClick = onAlbumSelected,
                                    chartExpanded = chartExpanded,
                                    onToggleChartExpanded = { chartExpanded = !chartExpanded },
                                )
                            }
                        }
                    } else {
                        val pageList =
                            when {
                                showingRecents -> recentsList
                                showingDiscover -> browseList
                                suggestionPage != null -> suggestionList
                                else -> resultList
                            }
                        key(pageList) {
                            LazyColumn(
                                state = pageList,
                                modifier =
                                    Modifier
                                        .weight(
                                            1f,
                                        ).fillMaxWidth()
                                        .offset { IntOffset(0, refresh.pull.coerceAtLeast(0f).roundToInt()) }.elasticColumn(top = false),
                                contentPadding = PaddingValues(start = gutter, end = gutter, bottom = stripHeight + 32.dp),
                            ) {
                                if (showingRecents) {
                                    if (yourArtists.isNotEmpty()) {
                                        item(key = "your-artists") { YourArtistsRow(yourArtists) { openSuggestion(it) } }
                                    }
                                    if (recentItems.isNotEmpty()) {
                                        item(key = "recents-head") {
                                            Row(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = DiscoverInset, end = DiscoverInset, top = 16.dp, bottom = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    "Recent",
                                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                                                    color = TextPrimary,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Text(
                                                    "Clear all",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                    color = accent,
                                                    modifier =
                                                        Modifier
                                                            .pressScale(onClick = { viewModel.clearHistory() }, scaleDown = 0.92f)
                                                            .padding(4.dp),
                                                )
                                            }
                                        }
                                        items(recentItems, key = { "recent-${it.key}" }) { item ->
                                            val s = remember(item) { item.toSuggestion() }
                                            Box(gliding().padding(horizontal = 12.dp)) {
                                                SuggestionRow(
                                                    s = s,
                                                    typed = "",
                                                    now = now,
                                                    onOpen = openSuggestion,
                                                    onFill = {},
                                                    onRemove = { viewModel.forget(item) },
                                                )
                                            }
                                        }
                                    }
                                    if (trendingSearches.isNotEmpty()) {
                                        item(key = "trending-head") {
                                            ShelfTitle("Trending now", Modifier.padding(top = 20.dp))
                                        }
                                        itemsIndexed(trendingSearches, key = { _, it -> "trend-${it.id}" }) { index, item ->
                                            Box(Modifier.padding(horizontal = 12.dp)) {
                                                TrendingSearchRow(rank = index + 1, item = item) {
                                                    keyboard?.hide()
                                                    item.track?.let { t -> onTrackSelected(t, trendingSearches.mapNotNull { it.track }) }
                                                }
                                            }
                                        }
                                    }
                                } else if (showingDiscover) {
                                    if (recentTracks.isNotEmpty()) {
                                        item(key = "recently-played") { RecentlyPlayedRow(recentTracks, onTrackSelected) }
                                    }
                                    discoverItems(
                                        state = discover,
                                        selectedTab = discoverTab,
                                        onSelectTab = {
                                            discoverTab = it
                                            chartExpanded = false
                                        },
                                        onTrackClick = onTrackSelected,
                                        onMoreClick = { actionsTrack = it },
                                        nowPlayingIsrc = nowPlayingIsrc,
                                        onArtistClick = onArtistSelected,
                                        onAlbumClick = onAlbumSelected,
                                        chartExpanded = chartExpanded,
                                        onToggleChartExpanded = { chartExpanded = !chartExpanded },
                                        onRetry = { viewModel.refreshDiscover() },
                                        onArtistItemClick = openArtistItem,
                                        onLoadMore = { viewModel.loadMoreFeed() },
                                        onStationClick = openStation,
                                        stationLoadingId = stationLoading,
                                        onStationLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            stationActions = it
                                        },
                                    )
                                } else {
                                    val loadingEmpty = overview.isEmpty && (state.isLoading || !overview.isFinal || !settled)
                                    val noResults = overview.isEmpty && !loadingEmpty

                                    if (suggestionPage != null) {
                                        if (fieldFocused) {
                                            item(key = "tags") {
                                                SearchTagRow(query = state.query, onQuery = viewModel::updateQuery, onPick = { submit(it) })
                                            }
                                        }
                                        correction?.let { item(key = "correction") { CorrectionRow(it) { submit(it) } } }
                                        suggestionItems(
                                            typed = state.query,
                                            page = suggestionPage,
                                            now = now,
                                            nowPlayingIsrc = nowPlayingIsrc,
                                            onOpen = openSuggestion,
                                            onFill = { viewModel.updateQuery("$it ") },
                                            onSearch = { submit(state.query) },
                                            leadActions = leadActions,
                                            onMore = leadMore,
                                        )
                                        return@LazyColumn
                                    }
                                    if (!overview.isEmpty) {
                                        item(key = "scopes") { SearchScopeRow(resultTabs, activeScope) { pickedScope = it } }
                                    }
                                    correction?.let { item(key = "correction") { CorrectionRow(it) { submit(it) } } }

                                    if (hasYoutube && activeScope == SearchScope.SONGS) {
                                        item(key = "filters") {
                                            Row(
                                                Modifier.fillMaxWidth().padding(horizontal = DiscoverInset, vertical = 4.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Pill("All", activeFilter == FILTER_ALL) { filter = FILTER_ALL }
                                                Pill("Catalog", activeFilter == FILTER_CATALOG) { filter = FILTER_CATALOG }
                                                Pill("YouTube", activeFilter == FILTER_YOUTUBE) { filter = FILTER_YOUTUBE }
                                            }
                                        }
                                    }

                                    when {
                                        loadingEmpty -> {
                                            items(8, key = { "skeleton-$it" }) {
                                                TrackRowSkeleton(Modifier.padding(horizontal = DiscoverInset))
                                            }
                                        }

                                        noResults -> {
                                            item(key = "empty") {
                                                if (state.error != null) SearchUnavailable(viewModel::retry) else NoResults(state.query)
                                            }
                                        }

                                        else -> {
                                            overviewItems(
                                                overview = overview,
                                                pages = pages,
                                                scope = activeScope,
                                                songs = allSongs,
                                                wide = wide,
                                                resultCell = resultCell,
                                                onScope = { pickedScope = it },
                                                onArtist = { a ->
                                                    viewModel.remember(Suggestion.Artist(a.name, a.imageUrl, a.id, a.fans, followed = false))
                                                    keyboard?.hide()
                                                    openArtistNamed(a.name)
                                                },
                                                onAlbum = { a ->
                                                    viewModel.remember(Suggestion.Album(a.title, a.artist, a.imageUrl, a.id))
                                                    keyboard?.hide()
                                                    if (a.id > 0) {
                                                        onAlbumSelected(
                                                            DiscoverItem(
                                                                id = FeedRepository.DEEZER_ALBUM_PREFIX + a.id,
                                                                title = a.title,
                                                                subtitle = a.artist,
                                                                imageUrl = a.imageUrl.orEmpty(),
                                                            ),
                                                        )
                                                    } else {
                                                        viewModel.updateQuery("${a.title} ${a.artist}".trim())
                                                    }
                                                },
                                                onPlaylist = { p ->
                                                    viewModel.remember(Suggestion.Text(state.query, Suggestion.Origin.RECENT))
                                                    keyboard?.hide()
                                                    viewModel.playPlaylist(
                                                        p,
                                                        onReady = { first, queue -> onTrackSelected(first, queue) },
                                                        onFailed = {
                                                            notifier.show(
                                                                "Couldn\u2019t load that playlist. Check your connection and try again.",
                                                                com.gamut.core.designsystem.NoticeKind.Warning,
                                                            )
                                                        },
                                                    )
                                                },
                                                onSong = { t ->
                                                    viewModel.stopPreview()
                                                    viewModel.remember(t.toSuggestion())
                                                    onTrackSelected(t, allSongs)
                                                },
                                                onVideo = { v, all ->
                                                    viewModel.remember(Suggestion.Video(v.videoId, v.title, v.artist, plays = null))
                                                    keyboard?.hide()
                                                    watch(v.track, all.map { it.track })
                                                },
                                                onVideoMore = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    actionsTrack = it.track
                                                },
                                                nowPlayingIsrc = nowPlayingIsrc,
                                                leadActions = leadActions,
                                                onMore = leadMore,
                                                onLoadMore = viewModel::loadMore,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (!tvLayout) SlingshotIndicator(refresh, topOffsetPx = headerHeightPx)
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
        stationActions?.let { item ->
            StationPreviewSheet(
                item = item,
                cardIndex = stationCardIndex(discover, item),
                busy = stationBusy,
                loadTracks = viewModel::stationPreview,
                onDismiss = { stationActions = null },
                onPlay = {
                    stationActions = null
                    openStation(item)
                },
                onPlayTrack = { first, queue ->
                    stationActions = null
                    onTrackSelected(first, queue)
                },
                onAddToFavorites = {
                    stationBusy = true
                    viewModel.resolveStation(
                        item,
                        onReady = { tracks ->
                            val fresh = tracks.filter { it.isrc !in favoriteIsrcs }
                            fresh.forEach(onToggleFavorite)
                            stationBusy = false
                            stationActions = null
                            notifier.show(
                                if (fresh.isEmpty()) "Already in your favorites" else "Added ${fresh.size} songs to favorites",
                                com.gamut.core.designsystem.NoticeKind.Success,
                            )
                        },
                        onFailed = {
                            stationBusy = false
                            notifier.show("Couldn\u2019t load that station.", com.gamut.core.designsystem.NoticeKind.Warning)
                        },
                    )
                },
                onAddToPlaylist = {
                    stationActions = null
                    stationPicker = item
                },
            )
        }
        stationPicker?.let { item ->
            StationPlaylistSheet(
                playlists = playlists,
                accent = accent,
                onDismiss = { stationPicker = null },
                onPick = { playlistId ->
                    stationPicker = null
                    viewModel.resolveStation(
                        item,
                        onReady = { tracks ->
                            tracks.forEach { onAddToPlaylist(it, playlistId) }
                            notifier.show("Added ${tracks.size} songs to the playlist", com.gamut.core.designsystem.NoticeKind.Success)
                        },
                        onFailed = {
                            notifier.show("Couldn\u2019t load that station.", com.gamut.core.designsystem.NoticeKind.Warning)
                        },
                    )
                },
            )
        }
        savedTrack?.let { t ->
            SavedInSheet(
                track = t,
                playlists = playlists,
                accent = accent,
                showFavorites = true,
                onAddToPlaylist = { id -> onAddToPlaylist(t, id) },
                onDismiss = { savedTrack = null },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    accent: Color,
    focusRequester: FocusRequester,
    onFocusChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    armTick: Int = 0,
) {
    var focused by remember { mutableStateOf(false) }
    val focus by animateFloatAsState(if (focused) 1f else 0f, tween(180, easing = FastOutSlowInEasing), label = "search-focus")
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val remote = com.gamut.core.designsystem.isTv() || LocalInputModeManager.current.inputMode == InputMode.Keyboard
    var editing by remember { mutableStateOf(false) }
    var sawKeyboard by remember { mutableStateOf(false) }
    val imeVisible = WindowInsets.isImeVisible
    LaunchedEffect(imeVisible) {
        if (imeVisible) {
            if (editing) sawKeyboard = true
        } else if (remote && editing && sawKeyboard) {
            editing = false
            sawKeyboard = false
        }
    }
    val live = com.gamut.core.designsystem.LocalFocusLive.current
    LaunchedEffect(armTick) { if (armTick > 0) editing = true }
    LaunchedEffect(editing) {
        if (editing) {
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .height(44.dp)
                .then(
                    if (remote && !editing &&
                        !focused
                    ) {
                        Modifier.pressScale(onClick = { editing = true }, scaleDown = 0.99f)
                    } else {
                        Modifier
                    },
                ).clip(RoundedCornerShape(14.dp))
                .background(ink(0.06f + 0.03f * focus))
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                TablerIcons.Search,
                null,
                tint = ink(0.5f + 0.2f * focus),
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier =
                    Modifier
                        .weight(1f)
                        .focusProperties { canFocus = (!remote || editing || focused) && live }
                        .focusRequester(focusRequester)
                        .onFocusChanged {
                            focused = it.isFocused
                            if (!it.isFocused) editing = false
                            onFocusChange(it.isFocused)
                        },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions =
                    KeyboardActions(onSearch = {
                        keyboard?.hide()
                        if (remote) editing = false
                        onSubmit()
                    }),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                "Songs, artists, albums, videos",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextTertiary,
                                maxLines = 1,
                                modifier = Modifier.graphicsLayer { alpha = 1f - 0.35f * focus },
                            )
                        }
                        inner()
                    }
                },
            )
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = GamutMotion.badgeIn,
                exit = GamutMotion.badgeOut,
            ) {
                Box(
                    Modifier.size(36.dp).pressScale(onClick = { onQueryChange("") }, scaleDown = 0.85f),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(TablerIcons.Close, "Clear", tint = ink(0.5f), modifier = Modifier.size(16.dp))
                }
            }
        }
        AnimatedVisibility(
            visible = focused,
            enter = expandHorizontally(tween(240, easing = FastOutSlowInEasing)) + fadeIn(tween(200, delayMillis = 40)),
            exit = shrinkHorizontally(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(100)),
        ) {
            Text(
                "Cancel",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = accent,
                maxLines = 1,
                softWrap = false,
                modifier =
                    Modifier
                        .padding(start = 6.dp)
                        .pressScale(onClick = {
                            onQueryChange("")
                            focusManager.clearFocus()
                        }, scaleDown = 0.92f)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
internal fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
        color = TextTertiary,
        modifier = modifier.padding(top = 6.dp, bottom = 4.dp),
    )
}

@Composable
internal fun Pill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val onFill = onInk()
    val fill by animateColorAsState(if (selected) ink(0.92f) else ink(0.07f), tween(200), label = "pill-fill")
    val text by animateColorAsState(if (selected) onFill else ink(0.72f), tween(200), label = "pill-text")
    Box(
        Modifier
            .pressScale(onClick = onClick, scaleDown = 0.94f, focusCorner = 999.dp)
            .clip(CircleShape)
            .background(fill)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = text,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private const val TRENDING_ROWS = 6

@Composable
private fun PreviewOverlay(
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(modifier.clip(ThumbShape).background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
            Canvas(Modifier.size(16.dp)) {
                drawRoundRect(Color.White, cornerRadius = CornerRadius(2.5.dp.toPx()))
            }
        }
    }
}

@Composable
private fun NoResults(query: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(TablerIcons.Search, null, tint = ink(0.3f), modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            "No results for \u201C${query.trim()}\u201D",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            "Check the spelling, or try the artist or song title on its own.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SearchUnavailable(onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(TablerIcons.AlertTriangle, null, tint = ink(0.3f), modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            "Search can\u2019t be reached",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            "Check your connection. Your own music still comes up as you type.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Pill("Try again", true, onRetry)
    }
}

@Composable
internal fun onInk(): Color = if (ink().luminance() > 0.5f) Color(0xFF0B0B0D) else Color.White

internal fun formatDuration(ms: Long): String {
    if (ms <= 0L) return ""
    val total = ms / 1_000
    return "${total / 60}:${(total % 60).toString().padStart(2, '0')}"
}

internal fun formatCount(n: Long): String =
    when {
        n >= 1_000_000_000 -> String.format(Locale.ROOT, "%.1fB", n / 1_000_000_000.0).replace(".0B", "B")
        n >= 1_000_000 -> String.format(Locale.ROOT, "%.1fM", n / 1_000_000.0).replace(".0M", "M")
        n >= 1_000 -> "${n / 1_000}K"
        else -> n.toString()
    }

private fun highlight(
    text: String,
    query: String,
    match: Color,
): AnnotatedString {
    val tokens = query.lowercase().split(' ').filter { it.isNotBlank() }
    val lower = text.lowercase()
    if (tokens.isEmpty() || lower.length != text.length) return AnnotatedString(text)
    val hit = BooleanArray(text.length)
    tokens.forEach { t ->
        var i = lower.indexOf(t)
        while (i >= 0) {
            for (k in i until i + t.length) hit[k] = true
            i = lower.indexOf(t, i + t.length)
        }
    }
    return buildAnnotatedString {
        append(text)
        var k = 0
        while (k < text.length) {
            if (hit[k]) {
                val start = k
                while (k < text.length && hit[k]) k++
                addStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = match), start, k)
            } else {
                k++
            }
        }
    }
}

private val YouTubeGlyph: ImageVector by lazy {
    ImageVector
        .Builder(
            name = "YouTube",
            defaultWidth = 32.dp,
            defaultHeight = 32.dp,
            viewportWidth = 32f,
            viewportHeight = 32f,
        ).addPath(
            pathData =
                PathParser()
                    .parsePathString(
                        "M24.325 8.309s-2.655-.334-8.357-.334c-5.517 0-8.294.334-8.294.334A2.675 2.675 0 0 0 5 10.984v10.034" +
                            "a2.675 2.675 0 0 0 2.674 2.676s2.582.332 8.294.332c5.709 0 8.357-.332 8.357-.332A2.673 2.673 0 0 0 27 21.018" +
                            "V10.982a2.673 2.673 0 0 0-2.675-2.673zM13.061 19.975V12.03L20.195 16l-7.134 3.975z",
                    ).toNodes(),
            fill = SolidColor(Color.Black),
        ).build()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun InteractiveSurface(
    shape: Shape,
    pressedScale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onLongClick: (() -> Unit)? = null,
    content: @Composable RowScope.(active: Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val pulsed by interaction.collectIsPulsedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pulsed) pressedScale else 1f,
        animationSpec = GamutMotion.press(pulsed),
        label = "surface-scale",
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
        label = "surface-tint",
    )
    Row(
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }.then(modifier)
            .clip(shape)
            .background(tint)
            .hoverable(interaction)
            .focusRing(shape)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ).padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) { content(this, hovered || pressed) }
}

@Composable
private fun TrackResultRow(
    track: Track,
    query: String,
    isResolving: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    accent: Color,
    onMore: () -> Unit,
    onLongPress: () -> Unit,
    onAdd: () -> Unit,
    onTrackSelected: (Track) -> Unit,
    isPreviewing: Boolean = false,
    previewLoading: Boolean = false,
    onPreview: (() -> Unit)? = null,
) {
    InteractiveSurface(
        shape = RowShape,
        pressedScale = 0.97f,
        onClick = { onTrackSelected(track) },
        onLongClick = onLongPress,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    ) { active ->
        val isYoutubeThumb = track.isVideo
        Box(
            if (onPreview != null) {
                Modifier
                    .clip(ThumbShape)
                    .focusRing(ThumbShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = if (isPreviewing) "Stop preview" else "Play preview",
                        onClick = onPreview,
                    )
            } else {
                Modifier
            },
        ) {
            ArtImage(
                url = remember(track.albumArtUrl) { thumbArtUrl(track.albumArtUrl, 256) },
                modifier =
                    Modifier
                        .trackArtSize(track.albumArtUrl, 48.dp)
                        .clip(ThumbShape)
                        .thumbnailBorder(ThumbShape),
                fallback = { ArtworkFallbackIcon() },
            )
            if (isPreviewing) {
                PreviewOverlay(previewLoading, Modifier.matchParentSize())
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isPlaying) NowPlayingBars(color = accent, modifier = Modifier.padding(end = 8.dp))
                val titleColor = if (isPlaying) accent else ink(0.95f)
                ExplicitMark(track.isExplicit, ink(0.6f))
                Text(
                    text = highlight(track.title, query, if (isPlaying) accent else TextPrimary),
                    style =
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (track.source == TrackSource.YOUTUBE && isYoutubeThumb) {
                    Icon(YouTubeGlyph, "From YouTube", tint = ink(0.6f), modifier = Modifier.padding(end = 4.dp).size(14.dp))
                }
                val subtitle =
                    if (isResolving) {
                        "Checking a verified source\u2026"
                    } else {
                        listOfNotNull(track.artist, track.album?.takeIf { it.isNotBlank() }).joinToString(" \u00B7 ")
                    }
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
        if (isResolving) {
            CircularProgressIndicator(Modifier.size(14.dp), color = accent, strokeWidth = 1.5.dp)
            Spacer(Modifier.width(8.dp))
        } else {
            val playAlpha by animateFloatAsState(if (active) 0.9f else 0f, tween(140), label = "row-play")
            val duration = formatDuration(track.durationMs)
            Box(Modifier.padding(horizontal = 2.dp).width(32.dp), contentAlignment = Alignment.CenterEnd) {
                if (duration.isNotEmpty()) {
                    Text(
                        duration,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = TextTertiary,
                        modifier = Modifier.graphicsLayer { alpha = 1f - playAlpha },
                    )
                }
                Icon(
                    TablerIcons.Play,
                    null,
                    tint = ink(),
                    modifier = Modifier.size(14.dp).graphicsLayer { alpha = playAlpha },
                )
            }
        }
        RowIconButton(
            icon = if (isFavorite) TablerIcons.CircleCheck else TablerIcons.CirclePlus,
            description = if (isFavorite) "Saved" else "Add to favorites",
            tint = if (isFavorite) accent else ink(0.7f),
            onClick = onAdd,
            buttonSize = 32.dp,
            iconSize = 18.dp,
        )
        RowIconButton(TablerIcons.MoreVertical, "More options", ink(0.6f), onMore, buttonSize = 32.dp, iconSize = 18.dp)
    }
}

@Composable
internal fun RowIconButton(
    icon: ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit,
    buttonSize: Dp = 40.dp,
    iconSize: Dp = 24.dp,
) {
    Box(
        Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .bounceClickable(focusShape = CircleShape, role = androidx.compose.ui.semantics.Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint, modifier = Modifier.size(iconSize)) }
}

@Composable
internal fun ArtworkFallbackIcon() {
    Icon(TablerIcons.MusicNote, null, tint = ink(0.45f), modifier = Modifier.size(22.dp))
}
