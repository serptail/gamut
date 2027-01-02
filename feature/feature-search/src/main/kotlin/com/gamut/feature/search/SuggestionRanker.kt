package com.gamut.feature.search

import com.gamut.core.common.TrackIdentity
import kotlin.math.ln
import kotlin.math.pow

internal data class SuggestionPage(
    val best: Suggestion? = null,
    val rows: List<Suggestion> = emptyList(),
    val videos: List<Suggestion.Video> = emptyList(),
) {
    val isEmpty: Boolean get() = best == null && rows.isEmpty() && videos.isEmpty()
}

internal object SuggestionRanker {
    const val MIN_ENTITY_SCORE = 50
    const val MAX_TAGS = 1

    private const val YOUTUBE_FLOOR = MIN_ENTITY_SCORE + 2
    private const val LED_HERE = 72
    private const val HABIT = 34.0
    private const val FOLLOWED = 22.0
    private const val AFFINITY = 14.0
    private const val FAVORITE = 14.0
    private const val PLAYED = 12.0
    private const val SAVED = 5.0
    private const val FIRST_ON_YOUTUBE = 8.0
    private const val TOP_RELEVANCE = 70
    private const val OBSCURE_FANS = 2_000L
    private const val OBSCURE = 16.0

    private const val TAG_MIN_CHARS = 3
    private const val TAG_MIN_COVERAGE = 0.5
    private const val MS_PER_DAY = 86_400_000.0

    private class Scored(
        val suggestion: Suggestion,
        val score: Double,
    )

    private enum class Aim { ANY, ARTISTS, SONGS, ALBUMS, VIDEOS }

    private class Reading(
        val text: String,
        val match: String,
        val aim: Aim,
    )

    fun effectiveText(typed: String): String? = read(typed)?.text

    private fun read(typed: String): Reading? {
        val intent = QueryParser.parse(typed)
        if (intent.fields.isEmpty()) {
            if (BARE_FIELD_OPERATOR.containsMatchIn(typed)) return null
            return if (intent.wantsVideo) Reading(typed, intent.text, Aim.VIDEOS) else Reading(typed, typed, Aim.ANY)
        }
        if (intent.fields.size != 1 || intent.text.isNotBlank() || intent.vibes.isNotEmpty() || intent.genres.isNotEmpty()) return null
        val (field, value) = intent.fields.entries.single()
        val aim =
            when (field) {
                Field.ARTIST -> Aim.ARTISTS
                Field.TITLE -> Aim.SONGS
                Field.ALBUM -> Aim.ALBUMS
                Field.VIDEO -> Aim.VIDEOS
                Field.LYRICS, Field.PLAYLIST -> return null
            }
        return Reading(value, value, aim)
    }

    fun rank(
        typed: String,
        history: List<HistoryItem>,
        remote: RemoteSuggestions,
        submitted: Boolean = false,
        now: Long = System.currentTimeMillis(),
    ): List<Suggestion> = score(typed, history, remote, submitted, now).map { it.suggestion }

    fun page(
        typed: String,
        history: List<HistoryItem>,
        remote: RemoteSuggestions,
        submitted: Boolean = false,
        now: Long = System.currentTimeMillis(),
    ): SuggestionPage {
        val all = score(typed, history, remote, submitted, now).map { it.suggestion }
        val best = all.firstOrNull()?.takeIf { leads(it, typed, history) }
        val rows = all.filter { it !is Suggestion.Video && it !== best }
        val shown = (rows + listOfNotNull(best)).filterIsInstance<Suggestion.Song>().filter { it.isVideo }.mapTo(HashSet()) { it.videoId }
        return SuggestionPage(best, rows, all.filterIsInstance<Suggestion.Video>().filter { it !== best && it.videoId !in shown })
    }

    private fun leads(
        s: Suggestion,
        typed: String,
        history: List<HistoryItem>,
    ): Boolean {
        if (s is Suggestion.Text || s is Suggestion.Tag) return false
        val q = SearchKey(read(typed)?.match ?: return false)
        return nameRelevance(q, s) >= TOP_RELEVANCE || history.any { it.key == s.key && HistoryLog.ledFrom(it, typed) }
    }

    private fun score(
        typed: String,
        history: List<HistoryItem>,
        remote: RemoteSuggestions,
        submitted: Boolean,
        now: Long,
    ): List<Scored> {
        val reading = read(typed) ?: return emptyList()
        val budget = SuggestionPolicy.budget(reading.text, submitted)
        if (budget.hidden) return emptyList()
        val q = SearchKey(reading.match)
        val aim = reading.aim
        val habits = history.associateBy { it.key }

        fun habit(key: String): Double = habits[key]?.let { HistoryLog.habit(it, typed, now) * HABIT } ?: 0.0

        val scored = ArrayList<Scored>()

        if (aim == Aim.ANY) {
            history.forEach { item ->
                if (item.kind != HistoryKind.QUERY) return@forEach
                val m = Relevance.of(q, SearchKey(item.title))
                if (m >= MIN_ENTITY_SCORE) {
                    val habit = HistoryLog.habit(item, typed, now) * HABIT * 0.7
                    scored += Scored(Suggestion.Text(item.title, Suggestion.Origin.RECENT), m + 6.0 + habit)
                }
            }
            remote.completions.forEachIndexed { index, text ->
                val m = maxOf(Relevance.of(q, SearchKey(text)), 40)
                scored += Scored(Suggestion.Text(text, Suggestion.Origin.COMPLETION), m + 5.0 - index.coerceAtMost(8) * 1.5)
            }
            tagFor(q.folded)?.let { scored += it }
        }

        val remembered =
            history
                .filter { it.kind != HistoryKind.QUERY }
                .filter { HistoryLog.ledFrom(it, typed) || nameRelevance(q, it.toSuggestion()) >= MIN_ENTITY_SCORE }
                .map { it.toSuggestion() }
        val entities = merge(remote.entities + remembered).filter { it.fits(aim) }
        val seenOnYoutube = HashMap<String, Int>()
        entities.forEachIndexed { index, entity ->
            val order = if (entity.onYoutube()) seenOnYoutube.merge(entity::class.java.name, 1, Int::plus)!! - 1 else -1
            val led = habits[entity.key]?.let { HistoryLog.ledFrom(it, typed) } == true
            val relevance = maxOf(nameRelevance(q, entity), if (led) LED_HERE else 0, if (order >= 0) YOUTUBE_FLOOR else 0)
            if (relevance < MIN_ENTITY_SCORE) return@forEachIndexed
            val prior = if (order >= 0) FIRST_ON_YOUTUBE / (1 + order) else 0.0
            scored += Scored(entity, relevance + worth(entity, now) + habit(entity.key) + prior - index * 0.05)
        }

        return choose(scored, budget, q.folded, entities, aim)
    }

    private fun choose(
        scored: List<Scored>,
        budget: SuggestionBudget,
        typed: String,
        entities: List<Suggestion>,
        aim: Aim,
    ): List<Scored> {
        val names = entities.filterIsInstance<Suggestion.Artist>().mapTo(HashSet()) { TrackIdentity.fold(it.name) }
        val seen = hashSetOf("q:$typed")
        val out = ArrayList<Scored>()
        val videos = ArrayList<Scored>()
        val used = HashMap<String, Int>()

        fun room(
            kind: String,
            limit: Int,
        ): Boolean = (used[kind] ?: 0).let { n -> (n < limit).also { if (it) used[kind] = n + 1 } }

        for (item in scored.sortedByDescending { it.score }) {
            val s = item.suggestion
            if (!seen.add(s.key)) continue
            if (s is Suggestion.Video) {
                if (videos.size < SuggestionPolicy.MAX_VIDEOS) videos += item
                continue
            }
            if (out.size >= budget.maxRows) continue
            val fits =
                when (s) {
                    is Suggestion.Artist -> room("artist", if (aim == Aim.ARTISTS) budget.maxRows else budget.maxArtists)
                    is Suggestion.Song -> room("song", if (aim == Aim.SONGS) budget.maxRows else budget.maxSongs)
                    is Suggestion.Album -> room("album", if (aim == Aim.ALBUMS) budget.maxRows else budget.maxAlbums)
                    is Suggestion.Tag -> room("tag", MAX_TAGS)
                    is Suggestion.Text ->
                        TrackIdentity.fold(s.text) !in names &&
                            when (s.origin) {
                                Suggestion.Origin.RECENT -> room("recent", budget.maxRecents)
                                Suggestion.Origin.COMPLETION -> room("text", budget.maxCompletions)
                            }
                    is Suggestion.Video -> false
                }
            if (fits) out += item
        }
        return out + videos
    }

    private fun Suggestion.fits(aim: Aim): Boolean =
        when (aim) {
            Aim.ANY -> true
            Aim.ARTISTS -> this is Suggestion.Artist
            Aim.SONGS -> this is Suggestion.Song
            Aim.ALBUMS -> this is Suggestion.Album
            Aim.VIDEOS -> this is Suggestion.Video || this is Suggestion.Artist
        }

    private fun Suggestion.onYoutube(): Boolean =
        when (this) {
            is Suggestion.Artist -> fromYoutube
            is Suggestion.Song -> fromYoutube
            is Suggestion.Album -> fromYoutube
            is Suggestion.Video -> plays != null
            else -> false
        }

    private fun nameRelevance(
        q: SearchKey,
        entity: Suggestion,
    ): Int =
        when (entity) {
            is Suggestion.Artist -> Relevance.of(q, SearchKey(entity.name))
            is Suggestion.Song -> titled(q, entity.title, entity.artist, byArtist = 20)
            is Suggestion.Album -> titled(q, entity.title, entity.artist, byArtist = 28)
            is Suggestion.Video -> titled(q, entity.title, entity.artist, byArtist = 12)
            is Suggestion.Text, is Suggestion.Tag -> 0
        }

    private fun titled(
        q: SearchKey,
        title: String,
        artist: String,
        byArtist: Int,
    ): Int =
        maxOf(
            Relevance.of(q, SearchKey(title)),
            Relevance.of(q, SearchKey("$title $artist")) - 4,
            Relevance.of(q, SearchKey("$artist $title")) - 4,
            Relevance.of(q, SearchKey(artist)) - byArtist,
        )

    private fun worth(
        entity: Suggestion,
        now: Long,
    ): Double =
        when (entity) {
            is Suggestion.Artist ->
                popularity(entity.fans, 50_000_000.0, 20.0) + (if (entity.followed) FOLLOWED else 0.0) + entity.affinity * AFFINITY -
                    (if (entity.artistId > 0 && entity.fans < OBSCURE_FANS && !entity.followed && entity.affinity == 0.0) OBSCURE else 0.0)

            is Suggestion.Song ->
                popularity(entity.rank, 1_000_000.0, 12.0) - 4.0 +
                    (if (entity.favorite) FAVORITE else 0.0) +
                    (if (entity.track != null) SAVED else 0.0) +
                    (entity.playedAtMs?.let { PLAYED * 0.5.pow((now - it).coerceAtLeast(0L) / MS_PER_DAY / 14.0) } ?: 0.0)

            is Suggestion.Album -> -8.0
            is Suggestion.Video -> -6.0
            is Suggestion.Text, is Suggestion.Tag -> 0.0
        }

    private fun popularity(
        value: Long,
        ceiling: Double,
        weight: Double,
    ): Double = (ln(1.0 + value.coerceAtLeast(0L)) / ln(1.0 + ceiling)).coerceIn(0.0, 1.0) * weight

    fun merge(entities: List<Suggestion>): List<Suggestion> {
        val out = LinkedHashMap<String, Suggestion>()
        for (e in entities) {
            val had = out[e.key]
            out[e.key] =
                when {
                    had is Suggestion.Artist && e is Suggestion.Artist -> had.with(e)
                    had is Suggestion.Song && e is Suggestion.Song -> had.with(e)
                    had is Suggestion.Album && e is Suggestion.Album -> had.with(e)
                    had is Suggestion.Video && e is Suggestion.Video -> if (had.plays == null) e else had
                    else -> had ?: e
                }
        }
        return out.values.toList()
    }

    private fun Suggestion.Artist.with(other: Suggestion.Artist): Suggestion.Artist {
        val known = listOf(this, other).filter { it.artistId >= 0 }.maxByOrNull { it.fans }
        return copy(
            name = known?.name ?: name,
            artistId = known?.artistId ?: artistId,
            fans = known?.fans ?: maxOf(fans, other.fans),
            imageUrl = known?.imageUrl ?: imageUrl ?: other.imageUrl,
            followed = followed || other.followed,
            fromYoutube = fromYoutube || other.fromYoutube,
            affinity = maxOf(affinity, other.affinity),
        )
    }

    private fun Suggestion.Song.with(other: Suggestion.Song) =
        copy(
            imageUrl = imageUrl ?: other.imageUrl,
            rank = maxOf(rank, other.rank),
            explicit = explicit || other.explicit,
            fromYoutube = fromYoutube || other.fromYoutube,
            track = track ?: other.track,
            videoId = videoId ?: other.videoId,
            favorite = favorite || other.favorite,
            playedAtMs = listOfNotNull(playedAtMs, other.playedAtMs).maxOrNull(),
        )

    private fun Suggestion.Album.with(other: Suggestion.Album) =
        copy(
            imageUrl = imageUrl ?: other.imageUrl,
            albumId = if (albumId > 0) albumId else other.albumId,
            fromYoutube = fromYoutube || other.fromYoutube,
        )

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
                if (score > (best?.score ?: 0.0)) best = Scored(tag, score)
            }
        }
        Vocabulary.vibes.forEach { v -> consider(v.synonyms + v.id + v.label, Suggestion.Tag(v.label, "#${v.id}", "Vibe")) }
        Vocabulary.genres.forEach { g -> consider(g.synonyms + g.id + g.label, Suggestion.Tag(g.label, "#${g.id}", "Type")) }
        return best
    }
}

private val BARE_FIELD_OPERATOR = Regex("^\\s*[A-Za-z]+:\\s*$")
