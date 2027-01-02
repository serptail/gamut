package com.gamut.feature.search

import com.gamut.core.common.TrackIdentity

internal enum class SearchScope(val label: String) {
    TOP("Top"),
    SONGS("Songs"),
    VIDEOS("Videos"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
    LYRICS("Lyrics"),
    VIBES("Vibes"),
}

internal enum class Field { ARTIST, TITLE, ALBUM, LYRICS, PLAYLIST, VIDEO }

internal data class Vibe(
    val id: String,
    val label: String,
    val synonyms: Set<String>,
    val expansions: List<String>,
)

internal data class Genre(
    val id: String,
    val label: String,
    val synonyms: Set<String>,
    val deezerId: Int?,
)

internal object Vocabulary {
    val vibes: List<Vibe> =
        listOf(
            Vibe("chill", "Chill", setOf("chill", "relax", "relaxing", "calm", "mellow", "easy"), listOf("chill", "relax", "calm vibes")),
            Vibe("sad", "Sad", setOf("sad", "heartbreak", "heartbroken", "crying", "breakup", "melancholy"), listOf("sad songs", "heartbreak", "crying")),
            Vibe("happy", "Happy", setOf("happy", "feelgood", "joy", "cheerful", "upbeat", "sunny"), listOf("feel good", "happy hits", "upbeat")),
            Vibe("party", "Party", setOf("party", "club", "banger", "bangers", "turnup"), listOf("party hits", "club bangers", "party mix")),
            Vibe("workout", "Workout", setOf("workout", "gym", "training", "running", "cardio", "pump"), listOf("workout", "gym motivation", "running")),
            Vibe("focus", "Focus", setOf("focus", "study", "studying", "concentration", "work", "deepwork"), listOf("focus", "study music", "deep focus")),
            Vibe("sleep", "Sleep", setOf("sleep", "sleeping", "bedtime", "lullaby", "dreamy"), listOf("sleep", "peaceful sleep", "bedtime")),
            Vibe("romantic", "Romantic", setOf("romantic", "love", "lovesongs", "date", "slowdance"), listOf("love songs", "romantic", "date night")),
            Vibe("throwback", "Throwback", setOf("throwback", "nostalgia", "nostalgic", "oldschool", "retro"), listOf("throwback", "nostalgia", "old school")),
            Vibe("rainy", "Rainy day", setOf("rainy", "rain", "cozy", "autumn", "moody"), listOf("rainy day", "cozy", "moody")),
            Vibe("roadtrip", "Road trip", setOf("roadtrip", "driving", "drive", "travel", "highway"), listOf("road trip", "driving", "highway")),
            Vibe("energy", "Energy", setOf("energy", "energetic", "hype", "intense", "angry", "rage"), listOf("hype", "energy boost", "intense")),
            Vibe("lofi", "Lo-fi", setOf("lofi", "lo-fi", "lo fi"), listOf("lofi", "lofi beats", "lofi hip hop")),
            Vibe("morning", "Morning", setOf("morning", "sunrise", "wakeup"), listOf("morning", "wake up", "good morning")),
        )

    val genres: List<Genre> =
        listOf(
            Genre("pop", "Pop", setOf("pop"), 132),
            Genre("rap", "Rap & Hip-Hop", setOf("rap", "hiphop", "hip-hop", "hip hop", "trap", "drill"), 116),
            Genre("rnb", "R&B", setOf("rnb", "r&b", "r and b"), 165),
            Genre("rock", "Rock", setOf("rock", "punk", "grunge"), 152),
            Genre("dance", "Dance", setOf("dance", "house", "edm"), 113),
            Genre("alternative", "Alternative", setOf("alternative", "alt", "indie"), 85),
            Genre("electro", "Electro", setOf("electro", "electronic", "techno", "synthwave"), 106),
            Genre("latin", "Latin", setOf("latin", "reggaeton", "salsa", "bachata"), 197),
            Genre("africa", "Afro", setOf("afro", "afrobeats", "afrobeat", "amapiano", "african"), 2),
            Genre("jazz", "Jazz", setOf("jazz", "bebop", "swing"), 129),
            Genre("reggae", "Reggae", setOf("reggae", "dancehall", "ska"), 144),
            Genre("metal", "Metal", setOf("metal", "hardcore"), 464),
            Genre("classical", "Classical", setOf("classical", "orchestra", "piano", "symphony"), 98),
            Genre("soul", "Soul & Funk", setOf("soul", "funk", "motown"), 169),
        )

    val filler: Set<String> =
        setOf("songs", "song", "music", "tracks", "track", "playlist", "playlists", "mix", "vibe", "vibes", "mood", "type", "genre", "for", "to", "the", "a", "of", "me", "some", "beats")

    private val vibeByWord: Map<String, Vibe> =
        buildMap { vibes.forEach { v -> v.synonyms.forEach { put(TrackIdentity.fold(it).replace(" ", ""), v) } } }

    private val genreByWord: Map<String, Genre> =
        buildMap { genres.forEach { g -> g.synonyms.forEach { put(TrackIdentity.fold(it).replace(" ", ""), g) } } }

    fun vibe(word: String): Vibe? = vibeByWord[TrackIdentity.fold(word).replace(" ", "")]

    fun genre(word: String): Genre? = genreByWord[TrackIdentity.fold(word).replace(" ", "")]
}

internal data class QueryIntent(
    val raw: String,
    val text: String,
    val scope: SearchScope,
    val fields: Map<Field, String>,
    val vibes: List<Vibe>,
    val genres: List<Genre>,
    val softVibes: List<Vibe>,
    val softGenres: List<Genre>,
    val wantsVideo: Boolean = false,
) {
    val isTagOnly: Boolean get() = text.isBlank() && fields.isEmpty() && (vibes.isNotEmpty() || genres.isNotEmpty())

    val allVibes: List<Vibe> get() = (vibes + softVibes).distinct()
    val allGenres: List<Genre> get() = (genres + softGenres).distinct()

    val searchText: String get() = (listOf(text) + fields.values).filter { it.isNotBlank() }.joinToString(" ").trim()

    companion object {
        val EMPTY = QueryIntent("", "", SearchScope.TOP, emptyMap(), emptyList(), emptyList(), emptyList(), emptyList())
    }
}

internal object QueryParser {
    private val OPERATORS: Map<String, Field> =
        mapOf(
            "artist" to Field.ARTIST, "by" to Field.ARTIST, "singer" to Field.ARTIST,
            "title" to Field.TITLE, "song" to Field.TITLE, "track" to Field.TITLE,
            "album" to Field.ALBUM,
            "lyrics" to Field.LYRICS, "lyric" to Field.LYRICS, "words" to Field.LYRICS,
            "playlist" to Field.PLAYLIST, "list" to Field.PLAYLIST,
            "video" to Field.VIDEO, "videos" to Field.VIDEO, "watch" to Field.VIDEO,
        )

    private val LEADING_OPERATOR = Regex("^\\s*[A-Za-z]+:")

    fun withOperator(
        raw: String,
        operator: String,
    ): String {
        val op = operator.trim().lowercase().let { if (it.endsWith(":")) it else "$it:" }
        val existing = LEADING_OPERATOR.find(raw)?.value?.trim()?.lowercase()
        val rest = if (existing != null && existing.dropLast(1) in knownOperators) raw.substring(LEADING_OPERATOR.find(raw)!!.value.length).trim() else raw.trim()
        return if (existing == op) rest else op + rest
    }

    private val knownOperators: Set<String> get() = OPERATORS.keys + VIBE_OPERATORS + GENRE_OPERATORS

    private val VIBE_OPERATORS = setOf("vibe", "mood", "feel")
    private val GENRE_OPERATORS = setOf("genre", "type", "style")

    private val VIDEO_ENDINGS =
        listOf("official music video", "official video", "music videos", "music video", "video clip", "videoclip", "videos", "video", "mv")
            .map { it.split(' ') }

    private fun withoutVideoEnding(words: List<String>): List<String>? {
        val folded = words.map { TrackIdentity.fold(it) }
        val ending = VIDEO_ENDINGS.firstOrNull { folded.size > it.size && folded.takeLast(it.size) == it } ?: return null
        return words.dropLast(ending.size)
    }

    private data class Piece(val text: String, val quoted: Boolean)

    private fun pieces(input: String): List<Piece> {
        val out = ArrayList<Piece>()
        val buf = StringBuilder()
        var inQuote = false
        var quoted = false
        fun flush() {
            if (buf.isNotEmpty()) out += Piece(buf.toString(), quoted)
            buf.clear()
            quoted = false
        }
        for (ch in input) {
            when {
                ch == '"' -> {
                    inQuote = !inQuote
                    quoted = true
                }

                ch.isWhitespace() && !inQuote -> flush()
                else -> buf.append(ch)
            }
        }
        flush()
        return out
    }

    fun parse(raw: String): QueryIntent {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return QueryIntent.EMPTY

        val fields = LinkedHashMap<Field, String>()
        val vibes = LinkedHashSet<Vibe>()
        val genres = LinkedHashSet<Genre>()
        val free = ArrayList<String>()

        for (piece in pieces(trimmed)) {
            val p = piece.text
            val colon = p.indexOf(':')
            if (colon in 1 until p.length) {
                val op = p.substring(0, colon).lowercase()
                val value = p.substring(colon + 1).trim()
                val field = OPERATORS[op]
                when {
                    value.isEmpty() -> {
                        free += p
                        continue
                    }

                    field != null -> {
                        fields[field] = listOfNotNull(fields[field], value).joinToString(" ")
                        continue
                    }

                    op in VIBE_OPERATORS -> {
                        Vocabulary.vibe(value)?.let { vibes += it } ?: run { free += value }
                        continue
                    }

                    op in GENRE_OPERATORS -> {
                        Vocabulary.genre(value)?.let { genres += it } ?: run { free += value }
                        continue
                    }
                }
            }
            if (p.startsWith("#") && p.length > 1 && !piece.quoted) {
                val tag = p.substring(1)
                val v = Vocabulary.vibe(tag)
                val g = Vocabulary.genre(tag)
                when {
                    v != null -> vibes += v
                    g != null -> genres += g
                    else -> free += tag
                }
                continue
            }
            free += p
        }

        val spoken = free.flatMap { it.split(' ') }.filter { it.isNotBlank() }
        val named = if (fields.isEmpty()) withoutVideoEnding(spoken) else null
        val wantsVideo = named != null || Field.VIDEO in fields
        val words = named ?: spoken
        val meaningful = words.filter { TrackIdentity.fold(it) !in Vocabulary.filler }
        val naturalVibes = meaningful.mapNotNull { Vocabulary.vibe(it) }
        val naturalGenres = meaningful.mapNotNull { Vocabulary.genre(it) }
        val onlyTags = meaningful.isNotEmpty() && meaningful.all { Vocabulary.vibe(it) != null || Vocabulary.genre(it) != null }

        var text = (named ?: free).joinToString(" ").trim()
        var softVibes = emptyList<Vibe>()
        var softGenres = emptyList<Genre>()
        if (onlyTags && fields.isEmpty()) {
            vibes += naturalVibes
            genres += naturalGenres
            text = ""
        } else if (meaningful.size > 1) {
            softVibes = naturalVibes.distinct()
            softGenres = naturalGenres.distinct()
        }

        val scope =
            when {
                fields.containsKey(Field.LYRICS) -> SearchScope.LYRICS
                fields.containsKey(Field.PLAYLIST) -> SearchScope.PLAYLISTS
                wantsVideo -> SearchScope.VIDEOS
                fields.containsKey(Field.ALBUM) && fields.size == 1 && text.isBlank() -> SearchScope.ALBUMS
                fields.containsKey(Field.TITLE) && fields.size == 1 && text.isBlank() -> SearchScope.SONGS
                fields.containsKey(Field.ARTIST) && fields.size == 1 && text.isBlank() -> SearchScope.ARTISTS
                vibes.isNotEmpty() && text.isBlank() -> SearchScope.VIBES
                else -> SearchScope.TOP
            }

        return QueryIntent(
            raw = trimmed,
            text = text,
            scope = scope,
            fields = fields,
            vibes = vibes.toList(),
            genres = genres.toList(),
            softVibes = softVibes,
            softGenres = softGenres,
            wantsVideo = wantsVideo,
        )
    }
}
