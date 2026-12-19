package com.gamut.feature.search

import com.gamut.core.common.TrackIdentity
import com.gamut.core.database.FollowDao
import com.gamut.core.network.DeezerChartsApi
import com.gamut.core.network.YtmSuggestions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ln
import kotlin.math.min

sealed interface Suggestion {
    val key: String

    enum class Origin { RECENT, COMPLETION }

    data class Text(
        val text: String,
        val origin: Origin,
    ) : Suggestion {
        override val key: String get() = "q:" + TrackIdentity.fold(text)
    }

    data class Artist(
        val name: String,
        val imageUrl: String?,
        val artistId: Long,
        val fans: Long,
        val followed: Boolean,
        val fromYoutube: Boolean = false,
    ) : Suggestion {
        override val key: String get() = if (artistId >= 0) "artist:$artistId" else "artist:" + TrackIdentity.fold(name)
    }

    data class Song(
        val title: String,
        val artist: String,
        val imageUrl: String?,
        val rank: Long,
        val explicit: Boolean,
        val fromYoutube: Boolean = false,
    ) : Suggestion {
        override val key: String get() = "song:" + TrackIdentity.fold("$title $artist")

        val searchText: String get() = "$title $artist"
    }

    data class Album(
        val title: String,
        val artist: String,
        val imageUrl: String?,
        val albumId: Long,
        val fromYoutube: Boolean = false,
    ) : Suggestion {
        override val key: String get() = "album:" + TrackIdentity.fold("$title $artist")

        val searchText: String get() = "$title $artist"
    }

    data class Tag(
        val label: String,
        val query: String,
        val kind: String,
    ) : Suggestion {
        override val key: String get() = "tag:$query"
    }
}

data class RemoteSuggestions(
    val completions: List<String> = emptyList(),
    val entities: List<Suggestion> = emptyList(),
)

@Singleton
class SuggestionEngine
    @Inject
    constructor(
        private val completions: SearchSuggestionsRepository,
        private val catalog: DeezerChartsApi,
        private val follows: FollowDao,
    ) {
        private class Cached(
            val values: List<Suggestion>,
            val atMs: Long,
        )

        private val cache = ConcurrentHashMap<String, Cached>()

        @Volatile private var followed: List<Suggestion.Artist> = emptyList()

        @Volatile private var followedAtMs = 0L

        fun stream(typed: String): Flow<RemoteSuggestions> =
            channelFlow {
                val input = SuggestionRanker.effectiveText(typed) ?: ""
                val key = TrackIdentity.fold(input)
                if (key.length < MIN_LENGTH) {
                    send(RemoteSuggestions())
                    return@channelFlow
                }
                val mine = followedMatching(key)
                val mutex = Mutex()
                var deezer: List<Suggestion> = emptyList()
                var youtube: List<Suggestion> = emptyList()
                var current = RemoteSuggestions(completions.localFor(input), mine)
                send(current)

                suspend fun update(block: (RemoteSuggestions) -> RemoteSuggestions) =
                    mutex.withLock {
                        current = block(current)
                        send(current)
                    }

                launch {
                    // One YouTube Music call serves both the text completions and its own cards. Those cards cover
                    // regional catalogues (Arabic, Hindi, K-pop…) that Deezer's search finds little of.
                    val fetched = completions.fetch(input) ?: return@launch
                    update {
                        youtube = fetched.toEntities()
                        it.copy(completions = fetched.completions, entities = mine + deezer + youtube)
                    }
                }
                launch {
                    val found = entities(input) ?: return@launch
                    update {
                        deezer = found
                        it.copy(entities = mine + deezer + youtube)
                    }
                }
            }

        private fun YtmSuggestions.toEntities(): List<Suggestion> =
            artists.map { Suggestion.Artist(it.name, it.imageUrl, artistId = -1L, fans = 0L, followed = false, fromYoutube = true) } +
                songs.map { Suggestion.Song(it.title, it.artist, it.imageUrl, rank = 0L, explicit = it.explicit, fromYoutube = true) } +
                albums.map { Suggestion.Album(it.title, it.artist, it.imageUrl, albumId = -1L, fromYoutube = true) }

        private suspend fun followedMatching(key: String): List<Suggestion.Artist> {
            val now = System.currentTimeMillis()
            if (now - followedAtMs > FOLLOW_TTL_MS) {
                followed =
                    attempt {
                        follows.all().map {
                            Suggestion.Artist(
                                name = it.name,
                                imageUrl = it.imageUrl,
                                artistId = -1L,
                                fans = 0L,
                                followed = true,
                            )
                        }
                    } ?: followed
                followedAtMs = now
            }
            return followed.filter { SuggestionRanker.matchScore(key, it.name) >= SuggestionRanker.MIN_ENTITY_SCORE }.take(2)
        }

        private suspend fun entities(input: String): List<Suggestion>? {
            val key = TrackIdentity.fold(input)
            cache[key]?.takeIf { System.currentTimeMillis() - it.atMs < TTL_MS }?.let { return it.values }
            val text = input.trim()
            val out =
                withTimeoutOrNull(TIMEOUT_MS) {
                    coroutineScope {
                        val artists = async { attempt { catalog.searchArtists(text, ARTIST_LIMIT).data } }
                        val songs = async { attempt { catalog.searchTracks(text, SONG_LIMIT).data } }
                        val albums = async { attempt { catalog.searchAlbums(text, ALBUM_LIMIT).data } }
                        val a = artists.await()
                        val s = songs.await()
                        val b = albums.await()
                        if (a == null && s == null && b == null) return@coroutineScope null
                        buildList<Suggestion> {
                            a.orEmpty().forEach {
                                add(
                                    Suggestion.Artist(
                                        name = it.name,
                                        imageUrl = it.pictureBig ?: it.pictureXl,
                                        artistId = it.id,
                                        fans = it.fanCount ?: 0L,
                                        followed = false,
                                    ),
                                )
                            }
                            s.orEmpty().forEach {
                                add(
                                    Suggestion.Song(
                                        title = it.titleShort?.takeIf { t -> t.isNotBlank() } ?: it.title,
                                        artist = it.artist.name,
                                        imageUrl = it.album.coverBig ?: it.album.coverXl,
                                        rank = it.rank,
                                        explicit = it.explicitLyrics == true,
                                    ),
                                )
                            }
                            b.orEmpty().forEach {
                                val title = it.title ?: return@forEach
                                add(
                                    Suggestion.Album(
                                        title = title,
                                        artist = it.artist?.name.orEmpty(),
                                        imageUrl = it.coverBig ?: it.coverXl,
                                        albumId = it.id,
                                    ),
                                )
                            }
                        }
                    }
                } ?: return null
            if (cache.size >= MAX_ENTRIES) cache.clear()
            cache[key] = Cached(out, System.currentTimeMillis())
            return out
        }

        private suspend inline fun <T> attempt(block: () -> T): T? =
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

        private companion object {
            const val MIN_LENGTH = 2
            const val TIMEOUT_MS = 2_000L
            const val TTL_MS = 5 * 60 * 1_000L
            const val FOLLOW_TTL_MS = 60_000L
            const val MAX_ENTRIES = 80
            const val ARTIST_LIMIT = 3
            const val SONG_LIMIT = 5
            const val ALBUM_LIMIT = 4
        }
    }

internal object SuggestionRanker {
    const val MAX_ROWS = 8
    const val MIN_ENTITY_SCORE = 50
    private const val YOUTUBE_FLOOR = MIN_ENTITY_SCORE + 2
    const val MAX_TAGS = 1

    private const val TAG_MIN_CHARS = 3
    private const val TAG_MIN_COVERAGE = 0.5

    private data class Scored(
        val suggestion: Suggestion,
        val score: Double,
    )

    private enum class Aim { ANY, ARTISTS, SONGS, ALBUMS }

    private class Reading(
        val text: String,
        val aim: Aim,
    )

    fun effectiveText(typed: String): String? = read(typed)?.text

    private fun read(typed: String): Reading? {
        val intent = QueryParser.parse(typed)
        if (intent.fields.isEmpty()) {
            if (BARE_FIELD_OPERATOR.containsMatchIn(typed)) return null
            return Reading(typed, Aim.ANY)
        }
        if (intent.fields.size != 1 || intent.text.isNotBlank() || intent.vibes.isNotEmpty() || intent.genres.isNotEmpty()) return null
        val (field, value) = intent.fields.entries.single()
        val aim =
            when (field) {
                Field.ARTIST -> Aim.ARTISTS
                Field.TITLE -> Aim.SONGS
                Field.ALBUM -> Aim.ALBUMS
                Field.LYRICS, Field.PLAYLIST -> return null
            }
        return Reading(value, aim)
    }

    fun rank(
        typed: String,
        recents: List<String>,
        remote: RemoteSuggestions,
        submitted: Boolean = false,
    ): List<Suggestion> {
        val reading = read(typed) ?: return emptyList()
        val budget = SuggestionPolicy.budget(reading.text, submitted)
        if (budget.hidden) return emptyList()
        val q = TrackIdentity.fold(reading.text)
        val aim = reading.aim

        val scored = ArrayList<Scored>()

        if (aim == Aim.ANY) {
            recents.forEachIndexed { index, text ->
                val m = matchScore(q, text)
                if (m >= MIN_ENTITY_SCORE) {
                    scored += Scored(Suggestion.Text(text, Suggestion.Origin.RECENT), m + 30.0 - index.coerceAtMost(8))
                }
            }

            remote.completions.forEachIndexed { index, text ->
                val m = maxOf(matchScore(q, text), 40)
                scored += Scored(Suggestion.Text(text, Suggestion.Origin.COMPLETION), m + 5.0 - index.coerceAtMost(8) * 0.75)
            }

            tagFor(q)?.let { scored += it }
        }

        val entities =
            reconcileFollowed(remote.entities).filter {
                when (aim) {
                    Aim.ANY -> true
                    Aim.ARTISTS -> it is Suggestion.Artist
                    Aim.SONGS -> it is Suggestion.Song
                    Aim.ALBUMS -> it is Suggestion.Album
                }
            }
        entities.forEachIndexed { index, entity ->
            val s = entityScore(q, entity) ?: return@forEachIndexed
            scored += Scored(entity, s - index * 0.1)
        }

        val seen = HashSet<String>()
        seen += "q:$q"
        val sorted = scored.sortedByDescending { it.score }

        val artistNames = HashSet<String>()
        entities.forEach { if (it is Suggestion.Artist) artistNames += TrackIdentity.fold(it.name) }
        val out = ArrayList<Suggestion>()
        val outScores = ArrayList<Double>()
        var artists = 0
        var songs = 0
        var albums = 0
        var recentRows = 0
        var tags = 0
        for (item in sorted) {
            if (out.size >= budget.maxRows) break
            val s = item.suggestion
            if (!seen.add(s.key)) continue
            when (s) {
                is Suggestion.Artist -> {
                    if (artists++ >= budget.maxArtists) continue
                }

                is Suggestion.Song -> {
                    if (songs++ >= budget.maxSongs) continue
                }

                is Suggestion.Album -> {
                    if (albums++ >= budget.maxAlbums) continue
                }

                is Suggestion.Tag -> {
                    if (tags++ >= MAX_TAGS) continue
                }

                is Suggestion.Text -> {
                    if (s.origin == Suggestion.Origin.COMPLETION && TrackIdentity.fold(s.text) in artistNames) continue
                    if (s.origin == Suggestion.Origin.RECENT && recentRows++ >= budget.maxRecents) continue
                }
            }
            out += s
            outScores += item.score
        }
        return out.take(SuggestionPolicy.rowsToShow(budget, q.length, outScores))
    }

    private fun tagFor(q: String): Scored? {
        if (q.contains(' ') || q.length < 2) return null
        var best: Scored? = null

        fun consider(
            words: Collection<String>,
            tag: Suggestion.Tag,
        ) {
            for (word in words.map { TrackIdentity.fold(it).replace(" ", "") }) {
                if (word.isEmpty() || !word.startsWith(q)) continue
                if (word != q && q.length < TAG_MIN_CHARS) continue
                val coverage = q.length.toDouble() / word.length
                if (word != q && coverage < TAG_MIN_COVERAGE) continue
                val score = 62.0 + 20.0 * coverage
                if (best == null || score > best!!.score) best = Scored(tag, score)
            }
        }
        Vocabulary.vibes.forEach { v -> consider(v.synonyms + v.id + v.label, Suggestion.Tag(v.label, "#${v.id}", "Vibe")) }
        Vocabulary.genres.forEach { g -> consider(g.synonyms + g.id + g.label, Suggestion.Tag(g.label, "#${g.id}", "Type")) }
        return best
    }

    private fun reconcileFollowed(entities: List<Suggestion>): List<Suggestion> {
        val catalogNames = HashSet<String>()
        val followedNames = HashSet<String>()
        entities.forEach {
            if (it is Suggestion.Artist) {
                if (it.artistId >= 0) catalogNames += TrackIdentity.fold(it.name)
                if (it.followed) followedNames += TrackIdentity.fold(it.name)
            }
        }
        return entities.mapNotNull { e ->
            if (e !is Suggestion.Artist) return@mapNotNull e
            val name = TrackIdentity.fold(e.name)
            when {
                e.artistId < 0 && name in catalogNames -> null
                e.artistId >= 0 && name in followedNames -> e.copy(followed = true)
                else -> e
            }
        }
    }

    private fun entityScore(
        q: String,
        entity: Suggestion,
    ): Double? =
        when (entity) {
            is Suggestion.Artist -> {
                val m = trusted(matchScore(q, entity.name), entity.fromYoutube)
                if (m < MIN_ENTITY_SCORE) {
                    null
                } else {
                    m + popularity(entity.fans, 50_000_000.0, 20.0) + if (entity.followed) 25.0 else 0.0
                }
            }

            is Suggestion.Song -> {
                val m =
                    trusted(
                        maxOf(
                            matchScore(q, entity.title),
                            matchScore(q, "${entity.title} ${entity.artist}") - 5,
                            matchScore(q, entity.artist) - 20,
                        ),
                        entity.fromYoutube,
                    )
                if (m < MIN_ENTITY_SCORE) null else m + popularity(entity.rank, 1_000_000.0, 12.0) - 4.0
            }

            is Suggestion.Album -> {
                val m =
                    trusted(
                        maxOf(
                            matchScore(q, entity.title),
                            matchScore(q, "${entity.title} ${entity.artist}") - 5,
                        ),
                        entity.fromYoutube,
                    )
                if (m < MIN_ENTITY_SCORE) null else m - 8.0
            }

            is Suggestion.Text, is Suggestion.Tag -> {
                null
            }
        }

    /**
     * YouTube Music already ranked these against what was typed, including transliteration and typo
     * tolerance that the local text match cannot see, so its cards are never dropped for a weak text
     * match. They still rank below a strong local match.
     */
    private fun trusted(
        score: Int,
        fromYoutube: Boolean,
    ): Int = if (fromYoutube) maxOf(score, YOUTUBE_FLOOR) else score

    private fun popularity(
        value: Long,
        ceiling: Double,
        weight: Double,
    ): Double = (ln(1.0 + value.coerceAtLeast(0L)) / ln(1.0 + ceiling)).coerceIn(0.0, 1.0) * weight

    fun matchScore(
        q: String,
        candidate: String,
    ): Int {
        val c = TrackIdentity.fold(candidate)
        if (c.isEmpty() || q.isEmpty()) return 0
        if (c == q) return 100
        if (c.startsWith(q)) return 90 - min(10, (c.length - q.length) / 3)
        val words = c.split(' ').filter { it.isNotEmpty() }
        if (words.any { it.startsWith(q) }) return 70
        val tokens = q.split(' ').filter { it.isNotEmpty() }
        if (tokens.size > 1 && tokens.all { t -> words.any { it.startsWith(t) } }) return 65
        if (c.contains(q)) return 50
        if (q.length >= 4 && withinOneTypo(q, c)) return 35
        return 0
    }

    private fun withinOneTypo(
        q: String,
        c: String,
    ): Boolean {
        for (len in (q.length - 1)..(q.length + 1)) {
            if (len <= 0 || len > c.length) continue
            if (editDistanceAtMostOne(q, c.substring(0, len))) return true
        }
        return false
    }

    private fun editDistanceAtMostOne(
        a: String,
        b: String,
    ): Boolean {
        if (a == b) return true
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        var i = 0
        while (i < a.length && i < b.length && a[i] == b[i]) i++
        if (a.length == b.length) {
            if (a.substring(i + 1) == b.substring(i + 1)) return true
            return i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] && a.substring(i + 2) == b.substring(i + 2)
        }
        return if (a.length > b.length) a.substring(i + 1) == b.substring(i) else b.substring(i + 1) == a.substring(i)
    }
}

private val BARE_FIELD_OPERATOR = Regex("^\\s*[A-Za-z]+:\\s*$")
