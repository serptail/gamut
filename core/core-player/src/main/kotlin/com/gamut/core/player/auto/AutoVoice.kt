package com.gamut.core.player.auto

import com.gamut.core.model.Track
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

enum class VoiceFocus { ANY, SONG, ARTIST, ALBUM, PLAYLIST, GENRE }

data class VoiceRequest(
    val query: String = "",
    val focus: VoiceFocus = VoiceFocus.ANY,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val playlist: String = "",
)

enum class BuiltInList { FAVORITES, RECENTS, DOWNLOADS }

data class PlaylistRef(
    val id: Long,
    val name: String,
)

sealed interface VoicePlan {
    data class Anything(
        val shuffle: Boolean,
    ) : VoicePlan

    data class BuiltIn(
        val list: BuiltInList,
        val shuffle: Boolean,
    ) : VoicePlan

    data class Playlist(
        val playlist: PlaylistRef,
        val shuffle: Boolean,
    ) : VoicePlan

    data class Search(
        val text: String,
        val request: VoiceRequest,
        val shuffle: Boolean,
    ) : VoicePlan
}

internal object TextNorm {
    private val DIACRITICS = Regex("\\p{Mn}+")
    private val NON_ALNUM = Regex("[^\\p{L}\\p{N}]+")

    fun normalize(text: String): String =
        Normalizer
            .normalize(text, Normalizer.Form.NFD)
            .replace(DIACRITICS, "")
            .lowercase(Locale.ROOT)
            .replace(NON_ALNUM, " ")
            .trim()

    fun tokens(text: String): List<String> = normalize(text).split(' ').filter { it.isNotEmpty() }

    fun squash(text: String): String = normalize(text).replace(" ", "")
}

object VoiceQuery {
    const val MAX_CHARS = 120

    fun sanitize(raw: String?): String =
        raw
            .orEmpty()
            .filter { !it.isISOControl() }
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_CHARS)
            .trim()
}

object VoiceResolver {
    private val SHUFFLE_WORDS = setOf("shuffle", "shuffled", "random")
    private val LEADING_FILLER = setOf("play", "my", "some", "all", "the")
    private val TRAILING_FILLER = setOf("songs", "song", "music", "tracks", "track", "playlist", "playlists", "list")

    private val FAVORITES = setOf("favorite", "favorites", "favourite", "favourites", "liked", "likes", "saved", "library")
    private val RECENTS = setOf("recently played", "recently listened", "recent", "recents", "history", "last played")
    private val DOWNLOADS = setOf("download", "downloads", "downloaded", "offline")

    fun plan(
        request: VoiceRequest,
        playlists: List<PlaylistRef>,
    ): VoicePlan {
        val query = VoiceQuery.sanitize(request.query)
        val queryTokens = TextNorm.tokens(query)
        val shuffle = queryTokens.any { it in SHUFFLE_WORDS }
        val cleanedQuery = queryTokens.filterNot { it in SHUFFLE_WORDS }.joinToString(" ")

        val hasStructured =
            listOf(request.title, request.artist, request.album, request.playlist).any { it.isNotBlank() }
        if (cleanedQuery.isEmpty() && !hasStructured) return VoicePlan.Anything(shuffle = true)

        val playlistWord = queryTokens.any { it == "playlist" || it == "playlists" }
        val asksPlaylist = request.focus == VoiceFocus.PLAYLIST || request.playlist.isNotBlank() || playlistWord
        val phrase = intentPhrase(request.playlist.ifBlank { cleanedQuery })

        if (phrase.isNotEmpty()) {
            exactPlaylist(phrase, playlists)?.let { return VoicePlan.Playlist(it, shuffle) }
            if (asksPlaylist) fuzzyPlaylist(phrase, playlists)?.let { return VoicePlan.Playlist(it, shuffle) }
            builtIn(phrase)?.let { return VoicePlan.BuiltIn(it, shuffle) }
        }

        val text =
            when {
                request.title.isNotBlank() && request.artist.isNotBlank() -> "${request.title} ${request.artist}"
                request.title.isNotBlank() -> request.title
                request.artist.isNotBlank() -> request.artist
                request.album.isNotBlank() -> request.album
                else -> cleanedQuery
            }
        return VoicePlan.Search(VoiceQuery.sanitize(text), request, shuffle)
    }

    internal fun intentPhrase(raw: String): String {
        val tokens = TextNorm.tokens(raw).filterNot { it in SHUFFLE_WORDS }.toMutableList()
        while (tokens.isNotEmpty() && tokens.first() in LEADING_FILLER) tokens.removeAt(0)
        while (tokens.isNotEmpty() && tokens.last() in TRAILING_FILLER) tokens.removeAt(tokens.lastIndex)
        return tokens.joinToString(" ")
    }

    private fun builtIn(phrase: String): BuiltInList? =
        when (phrase) {
            in FAVORITES -> BuiltInList.FAVORITES
            in RECENTS -> BuiltInList.RECENTS
            in DOWNLOADS -> BuiltInList.DOWNLOADS
            else -> null
        }

    private fun exactPlaylist(
        phrase: String,
        playlists: List<PlaylistRef>,
    ): PlaylistRef? = playlists.firstOrNull { intentPhrase(it.name) == phrase || TextNorm.squash(it.name) == TextNorm.squash(phrase) }

    private fun fuzzyPlaylist(
        phrase: String,
        playlists: List<PlaylistRef>,
    ): PlaylistRef? {
        val wanted = TextNorm.tokens(phrase)
        if (wanted.isEmpty()) return null
        return playlists
            .mapNotNull { playlist ->
                val name = TextNorm.normalize(playlist.name)
                val have = name.split(' ').toSet()
                val rank =
                    when {
                        name.startsWith(phrase) -> 2
                        wanted.all { it in have } -> 1
                        else -> return@mapNotNull null
                    }
                Triple(playlist, rank, name.length)
            }.sortedWith(compareByDescending<Triple<PlaylistRef, Int, Int>> { it.second }.thenBy { it.third })
            .firstOrNull()
            ?.first
    }
}

object VoiceRanker {
    fun rank(
        tracks: List<Track>,
        request: VoiceRequest,
        text: String,
    ): List<Track> =
        tracks
            .mapIndexed { index, track -> Triple(track, score(track, request, text), index) }
            .sortedWith(compareByDescending<Triple<Track, Int, Int>> { it.second }.thenBy { it.third })
            .map { it.first }

    fun select(
        tracks: List<Track>,
        request: VoiceRequest,
        text: String,
    ): List<Track> {
        val ranked = rank(tracks, request, text)
        val artistOnly =
            request.focus == VoiceFocus.ARTIST ||
                (request.artist.isNotBlank() && request.title.isBlank() && request.album.isBlank())
        val albumOnly = request.focus == VoiceFocus.ALBUM && request.album.isNotBlank()
        val matched =
            when {
                artistOnly -> ranked.filter { containsWords(it.artist, request.artist.ifBlank { text }) }
                albumOnly -> ranked.filter { containsWords(it.album.orEmpty(), request.album) }
                else -> return ranked
            }
        return matched.ifEmpty { ranked }
    }

    internal fun score(
        track: Track,
        request: VoiceRequest,
        text: String,
    ): Int {
        var total = 0
        total += field(track.title, request.title, 100, 70, 50, 40)
        total += field(track.artist, request.artist, 60, 45, 35, 25)
        total += field(track.album.orEmpty(), request.album, 30, 20, 15, 10)

        val query = VoiceQuery.sanitize(text)
        if (query.isNotEmpty()) {
            val everything = "${track.title} ${track.artist} ${track.album.orEmpty()}"
            total += (coverage(TextNorm.tokens(everything), TextNorm.tokens(query)) * 60).roundToInt()
            val q = TextNorm.normalize(query)
            val title = TextNorm.normalize(track.title)
            val artist = TextNorm.normalize(track.artist)
            if (q == title || q == "$title $artist" || q == "$artist $title") total += 40
        }
        return total
    }

    private fun field(
        have: String,
        wanted: String,
        exact: Int,
        prefix: Int,
        contains: Int,
        coverageMax: Int,
    ): Int {
        val f = TextNorm.normalize(have)
        val w = TextNorm.normalize(wanted)
        if (f.isEmpty() || w.isEmpty()) return 0
        return when {
            f == w || TextNorm.squash(f) == TextNorm.squash(w) -> exact
            f.startsWith(w) -> prefix
            " $f ".contains(" $w ") -> contains
            else -> (coverage(f.split(' '), w.split(' ')) * coverageMax).roundToInt()
        }
    }

    private fun coverage(
        have: List<String>,
        wanted: List<String>,
    ): Double {
        if (wanted.isEmpty()) return 0.0
        val hit = wanted.count { w -> have.any { it == w || (w.length >= 3 && it.startsWith(w)) } }
        return hit.toDouble() / wanted.size
    }

    private fun containsWords(
        have: String,
        wanted: String,
    ): Boolean {
        val f = TextNorm.normalize(have)
        val w = TextNorm.normalize(wanted)
        if (w.isEmpty()) return false
        return " $f ".contains(" $w ") || TextNorm.squash(f).contains(TextNorm.squash(w))
    }
}
