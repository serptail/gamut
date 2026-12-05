package com.gamut.core.player

import com.gamut.core.model.Track
import com.gamut.core.player.auto.VoiceRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

enum class FolderStyle { LIST, GRID }

enum class FolderKind { MIXED, PLAYLISTS, ALBUMS }

sealed interface BrowseEntry {
    val id: String

    data class Folder(
        override val id: String,
        val title: String,
        val subtitle: String? = null,
        val artUrl: String? = null,
        val kind: FolderKind = FolderKind.MIXED,
        val childStyle: FolderStyle = FolderStyle.LIST,
    ) : BrowseEntry

    data class Song(
        override val id: String,
        val track: Track,
    ) : BrowseEntry

    data class PlayAll(
        override val id: String,
        val title: String,
        val subtitle: String? = null,
    ) : BrowseEntry

    data class Notice(
        override val id: String,
        val title: String,
        val subtitle: String? = null,
    ) : BrowseEntry
}

data class BrowseQueue(
    val tracks: List<Track>,
    val startIndex: Int,
)

data class BrowseHints(
    val offline: Boolean = false,
    val rootLimit: Int = DEFAULT_ROOT_LIMIT,
) {
    companion object {
        const val DEFAULT_ROOT_LIMIT = 4
    }
}

interface BrowseTreeProvider {
    suspend fun children(
        parentId: String,
        hints: BrowseHints = BrowseHints(),
    ): List<BrowseEntry>

    suspend fun item(id: String): BrowseEntry?

    suspend fun queueFor(mediaId: String): BrowseQueue?

    suspend fun search(query: String): List<BrowseEntry.Song>

    suspend fun voice(request: VoiceRequest): BrowseQueue? = null

    suspend fun resumption(): BrowseQueue?

    val changes: Flow<String> get() = emptyFlow()

    val favoriteIsrcs: Flow<Set<String>> get() = flowOf(emptySet())

    suspend fun toggleFavorite(track: Track): Boolean = false

    companion object {
        const val ROOT = "root"
    }
}
