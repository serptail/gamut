package com.gamut.core.player.auto

import java.net.URLDecoder
import java.net.URLEncoder

sealed interface AutoList {
    data object Favorites : AutoList

    data object Recents : AutoList

    data object Downloads : AutoList

    data class Playlist(
        val id: Long,
    ) : AutoList

    data class Search(
        val query: String,
    ) : AutoList
}

sealed interface AutoEntry {
    data class Song(
        val isrc: String,
    ) : AutoEntry

    data object Play : AutoEntry

    data object Shuffle : AutoEntry
}

sealed interface AutoNode {
    data object Root : AutoNode

    data object RecentRoot : AutoNode

    data object PlaylistIndex : AutoNode

    data class Folder(
        val list: AutoList,
    ) : AutoNode

    data class Entry(
        val list: AutoList,
        val entry: AutoEntry,
    ) : AutoNode

    data class Notice(
        val code: String,
    ) : AutoNode
}

object AutoIds {
    const val ROOT = "root"
    const val RECENT_ROOT = "recent-root"
    const val FAVORITES = "fav"
    const val RECENTS = "recent"
    const val DOWNLOADS = "dl"
    const val PLAYLISTS = "pl"
    const val SEARCH = "search"
    const val NOTICE = "notice"

    const val MAX_LENGTH = 512

    private const val SEP = '|'
    private const val PLAY = "*play"
    private const val SHUFFLE = "*shuffle"

    fun format(node: AutoNode): String =
        when (node) {
            AutoNode.Root -> ROOT
            AutoNode.RecentRoot -> RECENT_ROOT
            AutoNode.PlaylistIndex -> PLAYLISTS
            is AutoNode.Notice -> "$NOTICE$SEP${node.code}"
            is AutoNode.Folder -> folderId(node.list)
            is AutoNode.Entry -> "${listPrefix(node.list)}$SEP${entryToken(node.entry)}"
        }

    fun song(
        list: AutoList,
        isrc: String,
    ): String = format(AutoNode.Entry(list, AutoEntry.Song(isrc)))

    fun parse(id: String): AutoNode? {
        if (id.isEmpty() || id.length > MAX_LENGTH) return null
        when (id) {
            ROOT -> return AutoNode.Root
            RECENT_ROOT -> return AutoNode.RecentRoot
            PLAYLISTS -> return AutoNode.PlaylistIndex
            FAVORITES -> return AutoNode.Folder(AutoList.Favorites)
            RECENTS -> return AutoNode.Folder(AutoList.Recents)
            DOWNLOADS -> return AutoNode.Folder(AutoList.Downloads)
        }
        if (SEP !in id) return null
        val head = id.substringBefore(SEP)
        val rest = id.substringAfter(SEP)
        return when (head) {
            FAVORITES -> entry(AutoList.Favorites, rest)
            RECENTS -> entry(AutoList.Recents, rest)
            DOWNLOADS -> entry(AutoList.Downloads, rest)
            NOTICE -> if (rest.isEmpty()) null else AutoNode.Notice(rest)
            PLAYLISTS -> {
                val playlistId = rest.substringBefore(SEP).toLongOrNull() ?: return null
                val list = AutoList.Playlist(playlistId)
                if (SEP in rest) entry(list, rest.substringAfter(SEP)) else AutoNode.Folder(list)
            }
            SEARCH -> {
                if (SEP !in rest) return null
                val query = decode(rest.substringBefore(SEP)) ?: return null
                entry(AutoList.Search(query), rest.substringAfter(SEP))
            }
            else -> null
        }
    }

    private fun entry(
        list: AutoList,
        token: String,
    ): AutoNode? =
        when (token) {
            "" -> null
            PLAY -> AutoNode.Entry(list, AutoEntry.Play)
            SHUFFLE -> AutoNode.Entry(list, AutoEntry.Shuffle)
            else -> AutoNode.Entry(list, AutoEntry.Song(token))
        }

    private fun entryToken(entry: AutoEntry): String =
        when (entry) {
            is AutoEntry.Song -> entry.isrc
            AutoEntry.Play -> PLAY
            AutoEntry.Shuffle -> SHUFFLE
        }

    private fun folderId(list: AutoList): String =
        when (list) {
            AutoList.Favorites -> FAVORITES
            AutoList.Recents -> RECENTS
            AutoList.Downloads -> DOWNLOADS
            is AutoList.Playlist -> "$PLAYLISTS$SEP${list.id}"
            is AutoList.Search -> throw IllegalArgumentException("a search is not a folder")
        }

    private fun listPrefix(list: AutoList): String =
        when (list) {
            AutoList.Favorites -> FAVORITES
            AutoList.Recents -> RECENTS
            AutoList.Downloads -> DOWNLOADS
            is AutoList.Playlist -> "$PLAYLISTS$SEP${list.id}"
            is AutoList.Search -> "$SEARCH$SEP${URLEncoder.encode(list.query, "UTF-8")}"
        }

    private fun decode(value: String): String? = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrNull()
}
