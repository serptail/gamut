package com.gamut

import com.gamut.core.database.DownloadDao
import com.gamut.core.database.RecentDao
import com.gamut.core.database.TrackDao
import com.gamut.core.database.toDomain
import com.gamut.core.model.Playlist
import com.gamut.core.model.Track
import com.gamut.core.player.BrowseEntry
import com.gamut.core.player.BrowseHints
import com.gamut.core.player.BrowseQueue
import com.gamut.core.player.BrowseTreeProvider
import com.gamut.core.player.FolderKind
import com.gamut.core.player.FolderStyle
import com.gamut.core.player.auto.AutoArt
import com.gamut.core.player.auto.AutoEntry
import com.gamut.core.player.auto.AutoIds
import com.gamut.core.player.auto.AutoList
import com.gamut.core.player.auto.AutoNode
import com.gamut.core.player.auto.AutoQueues
import com.gamut.core.player.auto.BuiltInList
import com.gamut.core.player.auto.PlaylistRef
import com.gamut.core.player.auto.VoicePlan
import com.gamut.core.player.auto.VoiceRanker
import com.gamut.core.player.auto.VoiceRequest
import com.gamut.core.player.auto.VoiceResolver
import com.gamut.feature.library.LibraryRepository
import com.gamut.feature.search.SearchRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryBrowseTree
    @Inject
    constructor(
        private val library: LibraryRepository,
        private val recents: RecentDao,
        private val downloads: DownloadDao,
        private val trackDao: TrackDao,
        private val searchRepository: SearchRepository,
    ) : BrowseTreeProvider {
        private val searchCache = LinkedHashMap<String, List<Track>>()

        override suspend fun children(
            parentId: String,
            hints: BrowseHints,
        ): List<BrowseEntry> =
            when (val node = AutoIds.parse(parentId)) {
                AutoNode.Root -> {
                    root(hints)
                }

                AutoNode.RecentRoot -> {
                    resumeSource()?.let { (list, tracks) -> listOf(songRow(list, tracks.first())) }.orEmpty()
                }

                AutoNode.PlaylistIndex -> {
                    val playlists = library.observePlaylists().first()
                    if (playlists.isEmpty()) listOf(notice("playlists")) else playlists.map(::playlistFolder)
                }

                is AutoNode.Folder -> {
                    rowsFor(node.list)
                }

                else -> {
                    emptyList()
                }
            }

        override suspend fun item(id: String): BrowseEntry? =
            when (val node = AutoIds.parse(id)) {
                null -> {
                    null
                }

                AutoNode.Root -> {
                    BrowseEntry.Folder(BrowseTreeProvider.ROOT, "Gamut")
                }

                AutoNode.RecentRoot -> {
                    recentsFolder()
                }

                AutoNode.PlaylistIndex -> {
                    playlistsFolder()
                }

                is AutoNode.Folder -> {
                    when (val list = node.list) {
                        AutoList.Favorites -> favoritesFolder()
                        AutoList.Recents -> recentsFolder()
                        AutoList.Downloads -> downloadsFolder()
                        is AutoList.Playlist -> library.observePlaylists().first().firstOrNull { it.id == list.id }?.let(::playlistFolder)
                        is AutoList.Search -> null
                    }
                }

                is AutoNode.Entry -> {
                    when (node.entry) {
                        is AutoEntry.Song -> queueFor(id)?.let { BrowseEntry.Song(id, it.tracks[it.startIndex]) }
                        AutoEntry.Play -> BrowseEntry.PlayAll(id, "Play all")
                        AutoEntry.Shuffle -> BrowseEntry.PlayAll(id, "Shuffle")
                    }
                }

                is AutoNode.Notice -> {
                    notice(node.code)
                }
            }

        override suspend fun queueFor(mediaId: String): BrowseQueue? =
            when (val node = AutoIds.parse(mediaId)) {
                is AutoNode.Entry -> {
                    val tracks = tracks(node.list)
                    when (val entry = node.entry) {
                        is AutoEntry.Song -> tracks.indexOfFirst { it.isrc == entry.isrc }.takeIf { it >= 0 }?.let { BrowseQueue(tracks, it) }
                        AutoEntry.Play -> queueOf(tracks, shuffle = false)
                        AutoEntry.Shuffle -> queueOf(tracks, shuffle = true)
                    }
                }

                is AutoNode.Folder -> {
                    queueOf(tracks(node.list), shuffle = false)
                }

                AutoNode.RecentRoot -> {
                    resumption()
                }

                else -> {
                    null
                }
            }

        override suspend fun search(query: String): List<BrowseEntry.Song> =
            searchTracks(query).map { BrowseEntry.Song(AutoIds.song(AutoList.Search(query), it.isrc), it) }

        override suspend fun voice(request: VoiceRequest): BrowseQueue? {
            val playlists = library.observePlaylists().first().map { PlaylistRef(it.id, it.name) }
            return when (val plan = VoiceResolver.plan(request, playlists)) {
                is VoicePlan.Anything -> {
                    queueOf(favorites().ifEmpty { recentTracks() }.ifEmpty { downloadedTracks() }, plan.shuffle)
                }

                is VoicePlan.BuiltIn -> {
                    val tracks =
                        when (plan.list) {
                            BuiltInList.FAVORITES -> favorites()
                            BuiltInList.RECENTS -> recentTracks()
                            BuiltInList.DOWNLOADS -> downloadedTracks()
                        }
                    queueOf(tracks, plan.shuffle)
                }

                is VoicePlan.Playlist -> {
                    queueOf(library.observeTracks(plan.playlist.id).first(), plan.shuffle)
                }

                is VoicePlan.Search -> {
                    val remote =
                        withTimeoutOrNull(REMOTE_SEARCH_MS) {
                            runCatching { searchRepository.search(plan.text).first().tracks }.getOrDefault(emptyList())
                        }.orEmpty()
                    val merged = (localMatches(plan.text) + remote).distinctBy { it.isrc }
                    queueOf(VoiceRanker.select(merged, plan.request, plan.text).take(VOICE_QUEUE_LIMIT), plan.shuffle)
                }
            }
        }

        override suspend fun resumption(): BrowseQueue? = resumeSource()?.second?.let { BrowseQueue(it, 0) }

        override val favoriteIsrcs: Flow<Set<String>> get() = library.observeFavoriteIsrcs()

        override suspend fun toggleFavorite(track: Track): Boolean {
            library.toggleFavorite(track)
            return track.isrc in library.observeFavoriteIsrcs().first()
        }

        override val changes: Flow<String> =
            merge(
                library.observeFavoriteIsrcs().distinctUntilChanged().drop(1).map { listOf(AutoIds.FAVORITES) },
                recents.observeTracks(RECENT_LIMIT).distinctUntilChanged().drop(1).map { listOf(AutoIds.RECENTS, AutoIds.RECENT_ROOT) },
                downloads.observeAll().distinctUntilChanged().drop(1).map { listOf(AutoIds.DOWNLOADS) },
                library.observePlaylists().distinctUntilChanged().drop(1).map { listOf(AutoIds.PLAYLISTS) },
            ).transform { ids -> ids.forEach { emit(it) } }

        private suspend fun root(hints: BrowseHints): List<BrowseEntry> {
            val tabs = listOf(recentsFolder(), favoritesFolder(), playlistsFolder(), downloadsFolder())
            val ordered = if (hints.offline) listOf(tabs[3]) + tabs.take(3) else tabs
            return ordered.take(hints.rootLimit.coerceAtLeast(1))
        }

        private fun recentsFolder() = BrowseEntry.Folder(AutoIds.RECENTS, "Recently played")

        private fun favoritesFolder() = BrowseEntry.Folder(AutoIds.FAVORITES, "Favorites")

        private fun downloadsFolder() = BrowseEntry.Folder(AutoIds.DOWNLOADS, "Downloads")

        private suspend fun playlistsFolder(): BrowseEntry.Folder {
            val grid = AutoArt.gridWorthy(library.observePlaylists().first().map { it.coverUri })
            return BrowseEntry.Folder(
                AutoIds.PLAYLISTS,
                "Playlists",
                kind = FolderKind.PLAYLISTS,
                childStyle = if (grid) FolderStyle.GRID else FolderStyle.LIST,
            )
        }

        private fun playlistFolder(playlist: Playlist) =
            BrowseEntry.Folder(
                AutoIds.format(AutoNode.Folder(AutoList.Playlist(playlist.id))),
                playlist.name,
                playlist.tags.joinToString(" · ").ifBlank { null },
                playlist.coverUri,
                FolderKind.PLAYLISTS,
            )

        private suspend fun rowsFor(list: AutoList): List<BrowseEntry> {
            val tracks = tracks(list)
            if (tracks.isEmpty()) return listOf(notice(noticeCode(list)))
            return buildList {
                if (tracks.size > 1 && list != AutoList.Recents) {
                    add(BrowseEntry.PlayAll(AutoIds.format(AutoNode.Entry(list, AutoEntry.Shuffle)), "Shuffle", "${tracks.size} songs"))
                }
                tracks.forEach { add(songRow(list, it)) }
            }
        }

        private fun songRow(
            list: AutoList,
            track: Track,
        ) = BrowseEntry.Song(AutoIds.song(list, track.isrc), track)

        private fun noticeCode(list: AutoList) =
            when (list) {
                AutoList.Favorites -> "favorites"
                AutoList.Recents -> "recents"
                AutoList.Downloads -> "downloads"
                is AutoList.Playlist -> "playlist"
                is AutoList.Search -> "search"
            }

        private fun notice(code: String): BrowseEntry.Notice {
            val (title, subtitle) =
                when (code) {
                    "favorites" -> "No favorites yet" to "Tap the heart on a song to keep it here"
                    "recents" -> "Nothing played yet" to "Songs you play show up here"
                    "downloads" -> "No downloads" to "Download songs in the app to play them offline"
                    "playlists" -> "No playlists yet" to "Create one in the app"
                    "playlist" -> "This playlist is empty" to null
                    else -> "Nothing here" to null
                }
            return BrowseEntry.Notice(AutoIds.format(AutoNode.Notice(code)), title, subtitle)
        }

        private suspend fun tracks(list: AutoList): List<Track> =
            when (list) {
                AutoList.Favorites -> favorites()
                AutoList.Recents -> recentTracks()
                AutoList.Downloads -> downloadedTracks()
                is AutoList.Playlist -> library.observeTracks(list.id).first()
                is AutoList.Search -> searchTracks(list.query)
            }

        private suspend fun resumeSource(): Pair<AutoList, List<Track>>? =
            listOf(AutoList.Recents, AutoList.Favorites, AutoList.Downloads)
                .firstNotNullOfOrNull { list -> tracks(list).takeIf { it.isNotEmpty() }?.let { list to it } }

        private fun queueOf(
            tracks: List<Track>,
            shuffle: Boolean,
        ): BrowseQueue? = if (tracks.isEmpty()) null else BrowseQueue(if (shuffle) AutoQueues.shuffled(tracks) else tracks, 0)

        private suspend fun favorites(): List<Track> = library.observeFavorites().first()

        private suspend fun recentTracks(): List<Track> = recents.observeTracks(RECENT_LIMIT).first().map { it.toDomain() }

        private suspend fun downloadedTracks(): List<Track> {
            val isrcs = downloads.observeAll().first().map { it.isrc }
            if (isrcs.isEmpty()) return emptyList()
            val byIsrc = isrcs.chunked(500).flatMap { trackDao.getByIsrcs(it) }.associateBy { it.isrc }
            return isrcs.mapNotNull { byIsrc[it]?.toDomain() }
        }

        private suspend fun localMatches(query: String): List<Track> {
            val words = query.lowercase().split(' ').filter { it.isNotEmpty() }
            if (words.isEmpty()) return emptyList()
            return trackDao
                .observeAll()
                .first()
                .asSequence()
                .filter { entity ->
                    val haystack = "${entity.title} ${entity.artist} ${entity.album.orEmpty()}".lowercase()
                    words.all { it in haystack }
                }.take(LOCAL_MATCH_LIMIT)
                .map { it.toDomain() }
                .toList()
        }

        private suspend fun searchTracks(query: String): List<Track> {
            val q = query.trim()
            if (q.isEmpty()) return recentTracks().ifEmpty { favorites() }.take(SEARCH_LIMIT)
            val key = q.lowercase()
            synchronized(searchCache) { searchCache[key] }?.let { return it }
            val remote =
                withTimeoutOrNull(REMOTE_SEARCH_MS) {
                    runCatching { searchRepository.search(q).first().tracks }.getOrDefault(emptyList())
                }.orEmpty()
            val merged = (localMatches(q) + remote).distinctBy { it.isrc }.take(SEARCH_LIMIT)
            synchronized(searchCache) {
                if (searchCache.size >= 8) searchCache.remove(searchCache.keys.first())
                if (merged.isNotEmpty()) searchCache[key] = merged
            }
            return merged
        }

        private companion object {
            const val RECENT_LIMIT = 50
            const val SEARCH_LIMIT = 40
            const val VOICE_QUEUE_LIMIT = 50
            const val LOCAL_MATCH_LIMIT = 100
            const val REMOTE_SEARCH_MS = 6_000L
        }
    }

@Module
@InstallIn(SingletonComponent::class)
abstract class BrowseTreeModule {
    @Binds abstract fun bindBrowseTree(impl: LibraryBrowseTree): BrowseTreeProvider
}
