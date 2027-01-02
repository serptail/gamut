package com.gamut.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gamut.core.common.TrackIdentity
import com.gamut.core.designsystem.splitArtists
import com.gamut.core.model.Track
import com.gamut.core.player.MusicPlayer
import com.gamut.feature.resolver.PrefetchCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val tracks: List<Track> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

internal data class SuggestionsUi(
    val typed: String = "",
    val page: SuggestionPage = SuggestionPage(),
    val correction: String? = null,
    val settled: Boolean = true,
)

internal object SuggestedSong {
    fun by(
        name: String,
        tracks: List<Track>,
    ): List<Track> {
        val whole = TrackIdentity.fold(name)
        return tracks.filter { whole == TrackIdentity.fold(it.artist) || whole in TrackIdentity.artists(it.artist) }
    }

    fun pick(
        song: Suggestion.Song,
        tracks: List<Track>,
    ): Track? {
        val wanted = TrackIdentity.key(song.title, song.artist)
        tracks.firstOrNull { TrackIdentity.key(it.title, it.artist) == wanted }?.let { return it }
        val title = TrackIdentity.fold(song.title)
        val artists = TrackIdentity.artists(song.artist)

        fun byThem(t: Track) = artists.isEmpty() || TrackIdentity.artists(t.artist).any { it in artists }
        return tracks.firstOrNull { TrackIdentity.fold(it.title) == title && byThem(it) }
            ?: tracks.firstOrNull { TrackIdentity.fold(it.title).startsWith(title) && byThem(it) }
    }
}

internal data class SectionPages(
    val songs: PagedList<Track> = PagedList(),
    val artists: PagedList<ArtistEntry> = PagedList(),
    val albums: PagedList<AlbumEntry> = PagedList(),
    val playlists: PagedList<PlaylistEntry> = PagedList(),
    val videos: PagedList<VideoEntry> = PagedList(),
)

private enum class PageKind { SONGS, ARTISTS, ALBUMS, PLAYLISTS, VIDEOS }

private data class Question(
    val text: String,
    val singleCovers: Boolean,
    val attempt: Int,
)

private class OverviewUpdate(
    val overview: SearchOverview,
    val songsFinal: Boolean,
    val failed: Boolean,
)

private class SongUpdate(
    val tracks: List<Track>,
    val isFinal: Boolean,
    val failed: Boolean,
)

private data class FeedTail(
    val sections: List<FeedSection> = emptyList(),
    val loading: Boolean = false,
    val exhausted: Boolean = false,
    val failed: Boolean = false,
)

private const val FEED_TAIL_ORDER_BASE = 100

private const val PREFETCH_LIMIT = 5
private const val MIN_QUERY_LENGTH = 2

private const val TYPING_PAUSE_MS = 450L

private const val YOUR_ARTISTS = 14
private const val DISCOVER_ERROR = "Discover is unavailable. Check your connection and try again."

private const val SUGGESTION_PLAY_TIMEOUT_MS = 6_000L

private const val PAGE_WAIT_MS = 5_000L

private const val MAX_EMPTY_PAGES = 3

private const val QUEUE_WAIT_MS = 45_000L

private val PLAYLIST_RETRY_DELAYS_MS = longArrayOf(1_500L, 4_000L)
private val DISCOVER_RETRY_DELAYS_MS = longArrayOf(4_000L, 12_000L, 30_000L)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel
    @Inject
    constructor(
        private val repository: SearchRepository,
        private val overviewRepository: OverviewRepository,
        private val musicPlayer: MusicPlayer,
        private val prefetch: PrefetchCoordinator,
        private val discoverRepository: DiscoverRepository,
        private val suggestionEngine: SuggestionEngine,
        private val localIndex: LocalIndex,
        private val history: SearchHistoryStore,
        private val previewPlayer: PreviewPlayer,
        private val coverArt: CoverArtPreferences,
    ) : ViewModel() {
        private val query = MutableStateFlow("")
        private val _state = MutableStateFlow(SearchUiState())
        val state: StateFlow<SearchUiState> = _state.asStateFlow()
        private val _discover = MutableStateFlow(DiscoverState())

        private val _tail = MutableStateFlow(FeedTail())
        private var moreJob: Job? = null
        private val consumedFeedIds = HashSet<String>()

        val discover: StateFlow<DiscoverState> =
            combine(_discover, _tail) { base, tail ->
                if (base.tabs.isEmpty()) {
                    base
                } else {
                    base.copy(
                        feed = base.feed + tail.sections,
                        feedLoadingMore = tail.loading,
                        feedExhausted = tail.exhausted,
                        feedFailed = tail.failed,
                    )
                }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, DiscoverState())

        private val _stationLoading = MutableStateFlow<String?>(null)

        val stationLoading: StateFlow<String?> = _stationLoading.asStateFlow()
        private var stationJob: Job? = null

        fun playStation(
            item: DiscoverItem,
            onReady: (Track, List<Track>) -> Unit,
            onFailed: () -> Unit,
        ) {
            if (_stationLoading.value == item.id) return
            stationJob?.cancel()
            stationJob =
                viewModelScope.launch {
                    _stationLoading.value = item.id
                    try {
                        val queue =
                            try {
                                discoverRepository.stationQueue(item)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                emptyList()
                            }
                        val first = queue.firstOrNull()
                        if (first != null) onReady(first, queue) else onFailed()
                    } finally {
                        if (_stationLoading.value == item.id) _stationLoading.value = null
                    }
                }
        }

        fun playSuggestedSong(
            song: Suggestion.Song,
            onReady: (Track, List<Track>) -> Unit,
            onFailed: () -> Unit,
        ) {
            suggestionJob?.cancel()
            suggestionJob =
                viewModelScope.launch {
                    (song.track ?: song.videoId?.takeIf { song.isVideo }?.let { videoTrack(it, song.title, song.artist) })?.let {
                        onReady(it, listOf(it))
                        return@launch
                    }
                    val tracks =
                        try {
                            withTimeoutOrNull(SUGGESTION_PLAY_TIMEOUT_MS) {
                                repository.search(song.searchText).first { it.isFinal }.tracks
                            }.orEmpty()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            emptyList()
                        }
                    val match = SuggestedSong.pick(song, tracks) ?: song.videoId?.let { videoTrack(it, song.title, song.artist) }
                    if (match != null) onReady(match, listOf(match)) else onFailed()
                }
        }

        fun playArtist(
            name: String,
            onReady: (Track, List<Track>) -> Unit,
            onFailed: () -> Unit,
        ) {
            suggestionJob?.cancel()
            suggestionJob =
                viewModelScope.launch {
                    val found =
                        try {
                            withTimeoutOrNull(SUGGESTION_PLAY_TIMEOUT_MS) { repository.search(name).first { it.isFinal }.tracks }.orEmpty()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            emptyList()
                        }
                    val songs = SuggestedSong.by(name, found)
                    val first = songs.firstOrNull()
                    if (first != null) onReady(first, songs) else onFailed()
                }
        }

        private var suggestionJob: Job? = null

        suspend fun albumTracks(item: DiscoverItem): List<Track>? = discoverRepository.album(item)?.tracks

        suspend fun albumItemFor(track: Track): DiscoverItem? = discoverRepository.albumItemFor(track)

        suspend fun playerShelves(track: Track): List<Track> = discoverRepository.playerShelves(track)

        suspend fun videosAfter(track: Track): List<Track> {
            val artist = splitArtists(track.artist).firstOrNull() ?: return emptyList()
            return VideoRanker.after(track, VideoRanker.rank(artist, overviewRepository.videosFor(artist)))
        }

        suspend fun followKey(artist: String): String? =
            try {
                discoverRepository.findArtistId(artist)?.let { "deezer:$it" }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

        suspend fun stationPreview(item: DiscoverItem): List<Track> =
            try {
                discoverRepository.stationQueue(item)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }

        fun resolveStation(
            item: DiscoverItem,
            onReady: (List<Track>) -> Unit,
            onFailed: () -> Unit,
        ) {
            viewModelScope.launch {
                val queue =
                    try {
                        discoverRepository.stationQueue(item)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        emptyList()
                    }
                if (queue.isEmpty()) onFailed() else onReady(queue)
            }
        }

        private val _overview = MutableStateFlow(SearchOverview())

        internal val overview: StateFlow<SearchOverview> = _overview.asStateFlow()

        private val _pages = MutableStateFlow(SectionPages())

        internal val pages: StateFlow<SectionPages> = _pages.asStateFlow()

        private val pageJobs = HashMap<PageKind, Job>()
        private var playlistJob: Job? = null

        private val submitted = MutableStateFlow<String?>(null)

        val sentQuery: StateFlow<String?> = submitted.asStateFlow()
        private val attempts = MutableStateFlow(0)

        val searchHistory: StateFlow<List<HistoryItem>> = history.items

        private val remoteSuggestions =
            query
                .flatMapLatest { value ->
                    suggestionEngine
                        .stream(value)
                        .map { value to it }
                        .catch { e -> if (e is CancellationException) throw e else emit(value to RemoteSuggestions()) }
                }

        internal val suggestions: StateFlow<SuggestionsUi> =
            combine(remoteSuggestions, history.items, submitted) { (typed, remote), log, sent ->
                SuggestionsUi(
                    typed = typed,
                    page = SuggestionRanker.page(typed, log, remote, submitted = sent == typed),
                    correction = SpellCheck.correction(typed, remote.completions),
                    settled = remote.settled,
                )
            }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, SuggestionsUi())

        private val _yourArtists = MutableStateFlow<List<Suggestion.Artist>>(emptyList())
        val yourArtists: StateFlow<List<Suggestion.Artist>> = _yourArtists.asStateFlow()

        fun refreshYourArtists() {
            viewModelScope.launch { _yourArtists.value = localIndex.favouriteArtists(YOUR_ARTISTS) }
        }

        fun remember(suggestion: Suggestion) {
            val typed = query.value.trim()

            fun catalogId(id: Long) = if (id > 0) id.toString() else ""
            val item =
                when (suggestion) {
                    is Suggestion.Text -> HistoryItem(HistoryKind.QUERY, suggestion.text.trim())
                    is Suggestion.Artist ->
                        HistoryItem(HistoryKind.ARTIST, suggestion.name, "", suggestion.imageUrl, catalogId(suggestion.artistId))

                    is Suggestion.Song ->
                        HistoryItem(HistoryKind.SONG, suggestion.title, suggestion.artist, suggestion.imageUrl, suggestion.videoId.orEmpty())

                    is Suggestion.Album ->
                        HistoryItem(HistoryKind.ALBUM, suggestion.title, suggestion.artist, suggestion.imageUrl, catalogId(suggestion.albumId))

                    is Suggestion.Video -> HistoryItem(HistoryKind.VIDEO, suggestion.title, suggestion.artist, null, suggestion.videoId)
                    is Suggestion.Tag -> return
                }
            history.add(item.copy(typed = typed))
        }

        fun forget(item: HistoryItem) = history.remove(item)

        fun clearHistory() = history.clear()

        fun submit(value: String) {
            val text = value.trim()
            if (text.isEmpty()) return
            remember(Suggestion.Text(text, Suggestion.Origin.RECENT))
            submitted.value = value
            updateQuery(value)
        }

        fun retry() = attempts.update { it + 1 }

        val preview: StateFlow<PreviewPlayer.State> = previewPlayer.state

        fun togglePreview(track: Track) {
            val url = track.previewUrl ?: return
            previewPlayer.toggle(track.isrc, url)
        }

        fun stopPreview() = previewPlayer.stop()

        override fun onCleared() {
            previewPlayer.stop()
            super.onCleared()
        }

        private var discoverJob: Job? = null

        private fun loadDiscover() {
            discoverJob?.cancel()
            discoverJob =
                viewModelScope.launch {
                    var autoRetries = 0
                    while (true) {
                        try {
                            discoverRepository.discoverFlow().collect { _discover.value = it }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                        val now = _discover.value
                        if (now.tabs.isEmpty() && (now.isLoading || now.error == null)) {
                            _discover.value = DiscoverState(isLoading = false, error = DISCOVER_ERROR)
                        }
                        if (_discover.value.tabs.isNotEmpty() || autoRetries >= DISCOVER_RETRY_DELAYS_MS.size) break
                        delay(DISCOVER_RETRY_DELAYS_MS[autoRetries++])
                        _discover.value = DiscoverState()
                    }
                }
        }

        fun refreshDiscover() {
            discoverRepository.clearCache()
            moreJob?.cancel()
            consumedFeedIds.clear()
            _tail.value = FeedTail()
            _discover.update { if (it.tabs.isEmpty()) DiscoverState() else it }
            loadDiscover()
        }

        fun loadMoreFeed() {
            val tail = _tail.value
            if (tail.loading || tail.exhausted || _discover.value.tabs.isEmpty()) return
            moreJob =
                viewModelScope.launch {
                    _tail.update { it.copy(loading = true, failed = false) }
                    val result =
                        try {
                            discoverRepository.moreFeed(consumedFeedIds.toSet(), FEED_TAIL_ORDER_BASE + _tail.value.sections.size)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                    if (result == null) {
                        _tail.update { it.copy(loading = false, failed = true) }
                        return@launch
                    }
                    consumedFeedIds += result.consumed
                    _tail.update {
                        it.copy(
                            sections = it.sections + listOfNotNull(result.section),
                            loading = false,
                            exhausted = result.exhausted,
                            failed = result.failed,
                        )
                    }
                }
        }

        suspend fun artistIdFor(item: DiscoverItem): Long? =
            try {
                discoverRepository.artistIdFor(item)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

        init {
            loadDiscover()
            viewModelScope.launch {
                combine(query, submitted) { value, sent -> value to (value == sent) }
                    .debounce { (_, sent) -> if (sent) 0L else TYPING_PAUSE_MS }
                    .let { settled ->
                        combine(settled, coverArt.preferSingleCovers, attempts) { (value, _), single, attempt ->
                            Question(value, single, attempt)
                        }
                    }.distinctUntilChanged()
                    .flatMapLatest { (value) ->
                        if (value.trim().length < MIN_QUERY_LENGTH) {
                            flowOf(OverviewUpdate(SearchOverview(isFinal = true), songsFinal = true, failed = false))
                        } else {
                            overviewFlow(QueryParser.parse(value))
                        }
                    }.collect { update ->
                        val stillSearching = query.value.trim().length >= MIN_QUERY_LENGTH
                        val shown = if (stillSearching) update.overview else SearchOverview(isFinal = true)
                        if (shown.intent.raw != _overview.value.intent.raw) resetPages()
                        _overview.value = shown
                        val tracks = shown.songs
                        _state.update {
                            it.copy(
                                tracks = tracks,
                                isLoading = stillSearching && !update.songsFinal,
                                error = if (update.failed && stillSearching && shown.isEmpty) "Search failed. Check your connection and try again." else null,
                            )
                        }
                        if (update.songsFinal && stillSearching && tracks.isNotEmpty()) {
                            prefetch.prefetch(tracks.take(PREFETCH_LIMIT))
                        }
                    }
            }
        }

        private fun overviewFlow(intent: QueryIntent): Flow<OverviewUpdate> {
            val songs =
                repository
                    .search(overviewRepository.pagedText(intent))
                    .map { SongUpdate(it.tracks, it.isFinal, failed = it.failed) }
                    .catch { emit(SongUpdate(emptyList(), isFinal = true, failed = true)) }
                    .onStart { emit(SongUpdate(emptyList(), isFinal = false, failed = false)) }
            val extras =
                overviewRepository
                    .extras(intent)
                    .catch { e -> if (e is CancellationException) throw e else emit(OverviewRepository.Extras(done = true)) }
                    .onStart { emit(OverviewRepository.Extras()) }
            return combine(songs, extras) { s, e ->
                val artists = OverviewRanker.rankArtists(intent, e.artists)
                val albums = OverviewRanker.rankAlbums(intent, e.albums, artists)
                val playlists = OverviewRanker.rankPlaylists(intent, e.playlists)
                val videos = VideoRanker.rank(intent.searchText, e.videos.items)
                val merged = OverviewRanker.diversify(OverviewRanker.withRelated(s.tracks, e.related))
                OverviewUpdate(
                    overview =
                        SearchOverview(
                            intent = intent,
                            top = OverviewRanker.pickTop(intent, merged, artists, albums, playlists, videos),
                            songs = merged,
                            artists = artists,
                            albums = albums,
                            playlists = playlists,
                            videos = videos,
                            moreVideos = e.videos.next,
                            isFinal = s.isFinal && e.done,
                        ),
                    songsFinal = s.isFinal,
                    failed = s.failed,
                )
            }
        }

        private fun resetPages() {
            pageJobs.values.forEach { it.cancel() }
            pageJobs.clear()
            videoCursor = null
            _pages.value = SectionPages()
        }

        internal fun loadMore(scope: SearchScope) {
            when (scope) {
                SearchScope.SONGS, SearchScope.LYRICS ->
                    loadPage<Track>(
                        kind = PageKind.SONGS,
                        read = { it.songs },
                        write = { p, v -> p.copy(songs = v) },
                        seed = { PagedList(nextIndex = SONG_FIRST_PAGE) },
                        fetch = { intent, index -> overviewRepository.songsPage(intent, index) },
                        rank = { intent, rows, shown ->
                            val on = shown.songs.mapTo(HashSet()) { TrackIdentity.key(it.title, it.artist) }
                            val candidates = rows.mapIndexed { i, t -> Candidate(t, popularity = 0.0, position = SONG_FIRST_PAGE + i) }
                            SearchRanking.rank(overviewRepository.pagedText(intent), candidates)
                                .filterNot { TrackIdentity.key(it.title, it.artist) in on }
                        },
                        key = { TrackIdentity.key(it.title, it.artist) },
                    )

                SearchScope.ARTISTS ->
                    loadPage<ArtistEntry>(
                        kind = PageKind.ARTISTS,
                        read = { it.artists },
                        write = { p, v -> p.copy(artists = v) },
                        seed = { o -> PagedList(o.artists, SECTION_FIRST_PAGE, exhausted = o.intent.isTagOnly) },
                        fetch = { intent, index -> overviewRepository.artistsPage(intent, index) },
                        rank = { intent, rows, _ -> OverviewRanker.rankArtists(intent, rows) },
                        key = { it.id.toString() },
                    )

                SearchScope.ALBUMS ->
                    loadPage<AlbumEntry>(
                        kind = PageKind.ALBUMS,
                        read = { it.albums },
                        write = { p, v -> p.copy(albums = v) },
                        seed = { o -> PagedList(o.albums, SECTION_FIRST_PAGE, exhausted = o.intent.isTagOnly) },
                        fetch = { intent, index -> overviewRepository.albumsPage(intent, index) },
                        rank = { intent, rows, shown -> OverviewRanker.rankAlbums(intent, rows, shown.artists) },
                        key = { it.id.toString() },
                    )

                SearchScope.PLAYLISTS, SearchScope.VIBES ->
                    loadPage<PlaylistEntry>(
                        kind = PageKind.PLAYLISTS,
                        read = { it.playlists },
                        write = { p, v -> p.copy(playlists = v) },
                        seed = { o -> PagedList(o.playlists, SECTION_FIRST_PAGE) },
                        fetch = { intent, index -> overviewRepository.playlistsPage(intent, index) },
                        rank = { intent, rows, _ -> OverviewRanker.rankPlaylists(intent, rows) },
                        key = { it.id.toString() },
                    )

                SearchScope.VIDEOS -> loadMoreVideos()

                SearchScope.TOP -> Unit
            }
        }

        private var videoCursor: Any? = null

        private fun loadMoreVideos() {
            if (pageJobs[PageKind.VIDEOS]?.isActive == true) return
            val asked = _overview.value.intent
            if (asked.raw.isBlank()) return
            pageJobs[PageKind.VIDEOS] =
                viewModelScope.launch {
                    val shown =
                        withTimeoutOrNull(PAGE_WAIT_MS) { _overview.first { it.intent.raw == asked.raw && it.isFinal } } ?: _overview.value
                    if (shown.intent.raw != asked.raw) return@launch
                    var page = _pages.value.videos
                    if (page.items.isEmpty()) {
                        page = PagedList(shown.videos)
                        videoCursor = shown.moreVideos
                    }

                    fun show(next: PagedList<VideoEntry>) {
                        if (_overview.value.intent.raw == asked.raw) _pages.update { it.copy(videos = next) }
                    }
                    repeat(MAX_EMPTY_PAGES) {
                        val cursor = videoCursor
                        if (cursor == null) {
                            show(page.copy(exhausted = true, loading = false))
                            return@launch
                        }
                        show(page.copy(loading = true, failed = false))
                        val more = overviewRepository.videosPage(asked, cursor)
                        if (more == null) {
                            show(page.copy(loading = false, failed = true))
                            return@launch
                        }
                        videoCursor = more.next
                        val known = page.items.mapTo(HashSet()) { it.videoId }
                        val fresh = VideoRanker.rank(asked.searchText, more.items).filter { it.videoId !in known }
                        page = page.copy(items = page.items + fresh, exhausted = more.next == null, loading = false, failed = false)
                        if (fresh.isNotEmpty() || page.exhausted) {
                            show(page)
                            return@launch
                        }
                    }
                    show(page.copy(exhausted = true, loading = false))
                }
        }

        private fun <T> loadPage(
            kind: PageKind,
            read: (SectionPages) -> PagedList<T>,
            write: (SectionPages, PagedList<T>) -> SectionPages,
            seed: (SearchOverview) -> PagedList<T>,
            fetch: suspend (QueryIntent, Int) -> OverviewRepository.PageResult<T>?,
            rank: (QueryIntent, List<T>, SearchOverview) -> List<T>,
            key: (T) -> String,
        ) {
            if (pageJobs[kind]?.isActive == true) return
            val asked = _overview.value.intent
            if (asked.raw.isBlank()) return
            pageJobs[kind] =
                viewModelScope.launch {
                    val settled = withTimeoutOrNull(PAGE_WAIT_MS) { _overview.first { it.intent.raw == asked.raw && it.isFinal } }
                    val shown = settled ?: _overview.value
                    if (shown.intent.raw != asked.raw) return@launch

                    var page = read(_pages.value)
                    if (page.items.isEmpty() && page.nextIndex == 0) page = seed(shown)
                    if (page.exhausted) {
                        _pages.update { write(it, page) }
                        return@launch
                    }
                    _pages.update { write(it, page.copy(loading = true, failed = false)) }

                    var emptyRun = 0
                    while (true) {
                        val result = fetch(asked, page.nextIndex)
                        if (result == null) {
                            if (_overview.value.intent.raw == asked.raw) _pages.update { write(it, page.copy(loading = false, failed = true)) }
                            return@launch
                        }
                        val before = page.items.size
                        page =
                            OverviewRanker.appendPage(
                                page,
                                rank(asked, result.items, shown),
                                requested = SEARCH_PAGE_SIZE,
                                rawCount = result.rawCount,
                                key = key,
                            )
                        if (page.items.size > before || page.exhausted) break
                        if (++emptyRun >= MAX_EMPTY_PAGES) {
                            page = page.copy(exhausted = true)
                            break
                        }
                    }
                    if (_overview.value.intent.raw == asked.raw) _pages.update { write(it, page) }
                }
        }

        internal fun playPlaylist(
            entry: PlaylistEntry,
            onReady: (Track, List<Track>) -> Unit,
            onFailed: () -> Unit,
        ) {
            playlistJob?.cancel()
            playlistJob =
                viewModelScope.launch {
                    val page = overviewRepository.playlistTracksPage(entry.id, 0, PlaylistQueue.limitFor(0))
                    val head = page?.items.orEmpty().distinctBy { it.isrc }
                    val first = head.firstOrNull()
                    if (page == null || first == null) {
                        onFailed()
                        return@launch
                    }
                    onReady(first, head)
                    appendRestOfPlaylist(entry, head, page.rawCount)
                }
        }

        private suspend fun appendRestOfPlaylist(
            entry: PlaylistEntry,
            head: List<Track>,
            firstRawCount: Int,
        ) {
            val anchor = head.mapTo(HashSet()) { it.isrc }
            withTimeoutOrNull(QUEUE_WAIT_MS) {
                musicPlayer.queue.first { q -> PlaylistQueue.holds(q.tracks.map { it.isrc }, anchor) }
            } ?: return
            var index = 0
            var rawCount = firstRawCount
            while (true) {
                index = PlaylistQueue.nextIndex(index, rawCount, entry.trackCount) ?: return
                val page = fetchPlaylistPage(entry.id, index) ?: return
                rawCount = page.rawCount
                val queued = musicPlayer.queue.value.tracks
                if (!PlaylistQueue.holds(queued.map { it.isrc }, anchor)) return
                val fresh = PlaylistQueue.fresh(page.items, queued.mapTo(HashSet()) { it.isrc })
                if (fresh.isNotEmpty()) musicPlayer.addAllToQueue(fresh)
            }
        }

        private suspend fun fetchPlaylistPage(
            id: Long,
            index: Int,
        ): OverviewRepository.PageResult<Track>? {
            var attempt = 0
            while (true) {
                overviewRepository.playlistTracksPage(id, index, PlaylistQueue.limitFor(index))?.let { return it }
                if (attempt >= PLAYLIST_RETRY_DELAYS_MS.size) return null
                delay(PLAYLIST_RETRY_DELAYS_MS[attempt++])
            }
        }

        fun updateQuery(value: String) {
            val changed = query.value != value
            if (submitted.value != value) submitted.value = null
            query.value = value
            val searching = value.trim().length >= MIN_QUERY_LENGTH
            _state.update {
                if (value.isBlank()) {
                    SearchUiState()
                } else {
                    it.copy(query = value, error = null, isLoading = if (searching) changed || it.isLoading else false)
                }
            }
        }
    }
