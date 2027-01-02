package com.gamut.feature.search

import com.gamut.core.common.TextMatch
import com.gamut.core.common.TrackIdentity
import com.gamut.core.model.PlayCount
import com.gamut.core.model.Track
import com.gamut.core.model.TrackSource
import com.gamut.core.network.YoutubeCandidate
import com.gamut.core.network.isValidYoutubeVideoId

internal enum class VideoKind(
    val label: String?,
) {
    OFFICIAL("Official video"),
    LIVE("Live"),
    LYRICS("Lyrics"),
    VISUALIZER("Visualizer"),
    AUDIO("Audio"),
    OTHER(null),
}

internal data class VideoEntry(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val views: Long,
    val kind: VideoKind,
) {
    val track: Track get() = videoTrack(videoId, title, artist, durationMs)
}

internal fun videoTrack(
    videoId: String,
    title: String,
    artist: String,
    durationMs: Long = 0L,
): Track =
    Track(
        isrc = "youtube:$videoId",
        title = title,
        artist = artist,
        durationMs = durationMs,
        albumArtUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
        source = TrackSource.YOUTUBE,
        youtubeVideoId = videoId,
    )

internal object VideoTitles {
    class Parts(
        val title: String,
        val artist: String,
        val kind: VideoKind,
    )

    private val PACKAGING =
        setOf(
            "official", "oficial", "officiel", "music", "video", "videoclip", "clip", "mv", "m", "v", "audio", "lyric", "lyrics",
            "letra", "visualizer", "visualiser", "visual", "hd", "hq", "4k", "8k", "uhd", "1080p", "720p", "explicit", "clean", "the",
            "full", "remastered", "upgrade", "with", "musical", "version",
        )
    private val GROUP = Regex("[(\\[\uFF08\u3010]([^)\\]\uFF09\u3011]*)[)\\]\uFF09\u3011]")
    private val TAIL =
        Regex("\\s*[-\u2013|]?\\s*\\b(official\\s+)?(music|lyrics?|hd)?\\s*\\b(video|audio|visuali[sz]er|mv)\\s*$", RegexOption.IGNORE_CASE)
    private val DASH = Regex("\\s+[-\u2013\u2014]\\s+")
    private val CHANNEL_NOISE = Regex("\\s*(vevo|- topic)$", RegexOption.IGNORE_CASE)
    private val SPACES = Regex("\\s+")

    private fun words(text: String) = TrackIdentity.fold(text).split(' ').filter { it.isNotEmpty() }

    fun read(
        rawTitle: String,
        rawArtist: String,
    ): Parts {
        val kind = kindOf(rawTitle)
        var title =
            GROUP.replace(rawTitle) { m ->
                val inside = words(m.groupValues[1])
                if (inside.isNotEmpty() && inside.all { it in PACKAGING }) " " else m.value
            }
        title = title.split('|').filterIndexed { i, part -> i == 0 || words(part).any { it !in PACKAGING } }.joinToString("|")
        TAIL.find(title)?.takeIf { it.range.first > 0 && title.substring(0, it.range.first).isNotBlank() && kind != VideoKind.OTHER }?.let {
            title = title.substring(0, it.range.first)
        }
        title = title.replace(SPACES, " ").trim().trim('-', '|', '\u2013').trim()

        var artist = if (PlayCount.matches(rawArtist)) "" else rawArtist.replace(CHANNEL_NOISE, "").trim()
        val halves = title.split(DASH, limit = 2)
        if (halves.size == 2) {
            val head = TrackIdentity.fold(halves[0]).replace(" ", "")
            val channel = TrackIdentity.fold(artist).replace(" ", "")
            if (channel.isEmpty()) {
                artist = halves[0].trim()
                title = halves[1].trim()
            } else if (head.isNotEmpty() && (channel.startsWith(head) || head.contains(channel))) {
                if (rawArtist != artist || ' ' !in artist) artist = halves[0].trim()
                title = halves[1].trim()
            }
        }
        return Parts(title.ifBlank { rawTitle.trim() }, artist, kind)
    }

    private fun kindOf(title: String): VideoKind {
        val w = words(title)
        val inGroups = GROUP.findAll(title).flatMap { words(it.groupValues[1]) }.toSet()

        fun has(vararg any: String) = any.any { it in w }
        val onStage = w.indexOf("live") > 0 && has("at", "from", "in", "session", "performance", "concert")
        val official = has("official", "oficial", "officiel")
        return when {
            "live" in inGroups || onStage -> VideoKind.LIVE
            has("lyric", "lyrics", "letra") && has("video", "lyric", "official") || "lyrics" in inGroups -> VideoKind.LYRICS
            has("visualizer", "visualiser") -> VideoKind.VISUALIZER
            official && has("audio") || inGroups == setOf("audio") -> VideoKind.AUDIO
            official && has("video", "mv", "clip", "videoclip") || "mv" in inGroups || inGroups == setOf("m", "v") -> VideoKind.OFFICIAL
            else -> VideoKind.OTHER
        }
    }
}

internal object VideoRanker {
    private const val MIN_MS = 45_000L
    private const val MAX_MS = 20 * 60_000L
    private const val MIN_RELEVANCE = 0.45
    private const val MAX_AFTER = 12

    private val SECONDHAND =
        TextMatch.DERIVATIVE - setOf("live", "acoustic", "style", "made", "famous", "remix") +
            setOf(
                "reaction", "reacts", "tutorial", "parody", "trailer", "teaser", "chords", "drum", "drums", "lesson", "review",
                "explained", "fanmade", "amv", "loop", "hour", "hours",
            )
    private val LONG_FORM = setOf("concert", "album", "mix", "full", "playlist", "live", "set", "festival", "documentary")

    fun entry(c: YoutubeCandidate): VideoEntry? {
        if (!isValidYoutubeVideoId(c.videoId)) return null
        val parts = VideoTitles.read(c.title, c.channelName)
        if (parts.artist.isBlank()) return null
        return VideoEntry(c.videoId, parts.title, parts.artist, c.durationMs, c.viewCount, parts.kind)
    }

    fun after(
        track: Track,
        found: List<VideoEntry>,
    ): List<Track> {
        fun song(title: String) = TrackIdentity.fold(title.substringBefore('(').substringBefore('[').ifBlank { title })
        val playing = song(VideoTitles.read(track.title, track.artist).title)
        return found.filter { it.videoId != track.youtubeVideoId && song(it.title) != playing }.take(MAX_AFTER).map { it.track }
    }

    fun rank(
        query: String,
        candidates: List<YoutubeCandidate>,
    ): List<VideoEntry> {
        val asked = TrackIdentity.fold(query).split(' ').filter { it.isNotEmpty() }.toSet()
        val scored =
            candidates.mapIndexedNotNull { i, c ->
                val e = entry(c) ?: return@mapIndexedNotNull null
                val longOk = asked.any { it in LONG_FORM }
                if (c.durationMs in 1 until MIN_MS || (c.durationMs > MAX_MS && !longOk)) return@mapIndexedNotNull null
                val relevance = relevance(query, e)
                if (relevance < MIN_RELEVANCE) return@mapIndexedNotNull null
                val extra = TrackIdentity.fold(c.title).split(' ').filter { it in SECONDHAND && it !in asked }
                var s = relevance * 0.58 + SearchRanking.viewsPopularity(c.viewCount) * 0.24 + 0.14 / (1 + 0.25 * i)
                s += kindWeight(e.kind, asked)
                if (extra.isNotEmpty()) s -= 0.35
                e to s
            }.sortedByDescending { it.second }
        return onePerSong(scored.map { it.first }, asked)
    }

    private fun relevance(
        query: String,
        e: VideoEntry,
    ): Double =
        if (query.isBlank()) {
            1.0
        } else {
            maxOf(
                FuzzyScore.score(query, "${e.artist} ${e.title}"),
                FuzzyScore.score(query, "${e.title} ${e.artist}"),
                FuzzyScore.score(query, e.title),
                FuzzyScore.score(query, e.artist) * 0.95,
                Relevance.of(query, e.artist) / 110.0,
            )
        }

    private fun kindWeight(
        kind: VideoKind,
        asked: Set<String>,
    ): Double =
        when (kind) {
            VideoKind.OFFICIAL -> 0.12
            VideoKind.LIVE -> if ("live" in asked) 0.20 else -0.04
            VideoKind.LYRICS -> if (asked.any { it.startsWith("lyric") }) 0.20 else -0.08
            VideoKind.VISUALIZER -> -0.02
            VideoKind.AUDIO -> -0.10
            VideoKind.OTHER -> 0.0
        }

    private fun onePerSong(
        ranked: List<VideoEntry>,
        asked: Set<String>,
    ): List<VideoEntry> {
        fun key(e: VideoEntry) = TrackIdentity.key(TextMatch.coreTitle(e.title), e.artist)
        val seen = HashSet<String>()
        val ids = HashSet<String>()
        return ranked.filter { e ->
            if (!ids.add(e.videoId)) return@filter false
            val wanted = (e.kind == VideoKind.LYRICS && asked.any { it.startsWith("lyric") }) || e.kind == VideoKind.LIVE
            seen.add(key(e) + if (wanted) "|" + e.kind.name else "")
        }
    }
}
