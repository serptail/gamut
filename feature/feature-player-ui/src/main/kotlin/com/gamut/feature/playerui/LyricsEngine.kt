package com.gamut.feature.playerui

import android.util.Base64
import com.gamut.core.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

internal enum class LyricsTier { Plain, Line, Word }

internal class FoundLyrics(
    val source: String,
    val tier: LyricsTier,
    val lines: List<LyricsLine>,
)

internal class LyricsQuery(
    val track: Track,
    val title: String,
    val rawTitle: String,
    val artist: String,
    val lead: String,
    val album: String?,
    val durationMs: Long,
) {
    val seconds: Int get() = (durationMs / 1000).toInt()
    val isrc: String? = LyricsEngine.isrcOf(track.isrc)
}

internal object LyricsEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private class Provider(
        val name: String,
        val best: LyricsTier,
        val timeoutMs: Long = 9_000L,
        val lazy: Boolean = false,
        val run: suspend (LyricsQuery, Documents) -> List<LyricsLine>?,
    )

    private val providers: List<Provider> =
        listOf(
            Provider("lrc.red", LyricsTier.Word) { q, d -> lrcRed(q, d) },
            Provider("BiniLyrics", LyricsTier.Word) { q, d -> bini(q, d) },
            Provider("BetterLyrics", LyricsTier.Word) { q, _ -> boidu(q, "https://lyrics-api.boidu.dev/getLyrics") },
            Provider("BetterLyrics Portato", LyricsTier.Word) { q, _ -> boidu(q, "https://lyrics-api.boidu.dev/qq/getLyrics") },
            Provider("Unison", LyricsTier.Word) { q, _ -> unison(q) },
            Provider("LRCLIB", LyricsTier.Line, timeoutMs = 20_000L) { q, _ -> lrclib(q) },
            Provider("KuGou", LyricsTier.Line) { q, _ -> kugou(q) },
            Provider("NetEase", LyricsTier.Line) { q, _ -> netease(q) },
            Provider("lyrics.ovh", LyricsTier.Plain, lazy = true) { q, _ -> lyricsOvh(q) },
        )

    suspend fun find(q: LyricsQuery): FoundLyrics? {
        val documents = Documents()
        val answered = AtomicInteger(0)
        val jobs: List<Pair<Provider, Deferred<FoundLyrics?>>> =
            providers.map { p ->
                p to
                    scope.async(start = if (p.lazy) CoroutineStart.LAZY else CoroutineStart.DEFAULT) {
                        try {
                            val lines = withTimeout(p.timeoutMs) { p.run(q, documents) }
                            answered.incrementAndGet()
                            lines?.let { validate(q, it) }?.let { FoundLyrics(p.name, tierOf(it), it) }
                        } catch (_: TimeoutCancellationException) {
                            null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: IOException) {
                            null
                        } catch (_: Exception) {
                            answered.incrementAndGet()
                            null
                        }
                    }
            }
        try {
            var best: FoundLyrics? = null
            for ((i, pair) in jobs.withIndex()) {
                val (provider, job) = pair
                if (provider.lazy && best != null) continue
                val found = job.await()
                if (found != null && (best == null || found.tier > best.tier)) best = found
                val held = best
                if (held != null) {
                    val ceiling = jobs.drop(i + 1).maxOfOrNull { it.first.best }
                    if (ceiling == null || ceiling <= held.tier) return held
                }
            }
            if (best == null && answered.get() == 0) throw IOException("lyrics lookup failed")
            return best
        } finally {
            jobs.forEach { it.second.cancel() }
            documents.cancel()
        }
    }

    private fun tierOf(lines: List<LyricsLine>) =
        when {
            lines.any { it.exact && it.words.isNotEmpty() } -> LyricsTier.Word
            lines.any { it.timestampMs > 0 } -> LyricsTier.Line
            else -> LyricsTier.Plain
        }

    private val creditLine =
        Regex(
            """^\s*(?:作词|作曲|编曲|制作人?|词|曲|lyrics?(?:\s+by)?|words(?:\s+by)?|music(?:\s+by)?|compos(?:er|ed(?:\s+by)?)|""" +
                """writ(?:er|ten(?:\s+by)?)|arrange(?:r|d(?:\s+by)?)|produc(?:er|ed(?:\s+by)?))\s*[:：]""",
            RegexOption.IGNORE_CASE,
        )
    private val instrumentalNotice =
        Regex("""纯音乐|没有填词|没有歌词|pure music|no lyrics|this song is an instrumental""", RegexOption.IGNORE_CASE)

    private fun validate(
        q: LyricsQuery,
        found: List<LyricsLine>,
    ): List<LyricsLine>? {
        val lines = found.filter { it.text.isNotBlank() }.trimCredits()
        if (lines.isEmpty()) return null
        if (lines.size <= 3 && lines.any { it.text.length < 80 && instrumentalNotice.containsMatchIn(it.text) }) return null
        val timed = lines.any { it.timestampMs > 0 }
        if (!timed) return lines.takeIf { it.size >= 3 }
        if (q.durationMs > 0 && lines.size >= 6) {
            val first = lines.first().timestampMs
            val last = lines.last().timestampMs
            if (last > q.durationMs + 20_000L) return null
            if (last < q.durationMs * 0.35) return null
            if (first > q.durationMs * 0.6) return null
        }
        return lines
    }

    private fun List<LyricsLine>.trimCredits(): List<LyricsLine> {
        var from = 0
        while (from < size && from < 8 && creditLine.containsMatchIn(this[from].text)) from++
        var to = size
        while (to > from && size - to < 4 && creditLine.containsMatchIn(this[to - 1].text)) to--
        return subList(from, to)
    }

    private val bracketed = Regex("""[(\[][^)\]]*[)\]]""")
    private val marks = Regex("""\p{Mn}+""")
    private val spaces = Regex("""\s+""")
    private val artistSplit =
        Regex("""\s*(?:,|&|;|/|\s+and\s+|\s+x\s+|\s+with\s+|\s+feat\.?\s+|\s+ft\.?\s+)\s*""", RegexOption.IGNORE_CASE)

    private val versionWords =
        setOf(
            "live", "remix", "remixed", "mix", "acoustic", "unplugged", "instrumental", "karaoke", "cappella", "acapella",
            "demo", "edit", "version", "cover", "sped", "slowed", "reverb", "nightcore", "lofi", "orchestral", "extended",
        )

    private fun norm(s: String): String =
        Normalizer
            .normalize(s, Normalizer.Form.NFD)
            .replace(marks, "")
            .lowercase(Locale.ROOT)
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .replace(spaces, " ")
            .trim()

    private fun core(title: String) = norm(title.replace(bracketed, " ").substringBefore(" - ")).ifEmpty { norm(title) }

    private fun version(title: String): Set<String> {
        val extras = bracketed.findAll(title).joinToString(" ") { it.value } + " " + title.substringAfter(" - ", "")
        return norm(extras).split(' ').filter { it in versionWords }.toSet()
    }

    private fun artistsOf(artist: String) = artist.split(artistSplit).map(::norm).filter { it.isNotEmpty() }.toSet()

    private fun sameRecording(
        q: LyricsQuery,
        title: String?,
        artist: String?,
        seconds: Double?,
        toleranceSeconds: Double,
    ): Boolean {
        if (title == null) return false
        if (core(title) != core(q.rawTitle)) return false
        if (version(title) != version(q.rawTitle)) return false
        val want = artistsOf(q.artist) + artistsOf(q.lead)
        if (want.isNotEmpty() && !artist.isNullOrBlank()) {
            val got = artistsOf(artist)
            if (got.none { g -> want.any { w -> w == g || g.contains(w) || w.contains(g) } }) return false
        }
        if (q.durationMs > 0 && seconds != null && abs(seconds - q.durationMs / 1000.0) > toleranceSeconds) return false
        return true
    }

    private fun distance(
        q: LyricsQuery,
        seconds: Double?,
    ) = if (q.durationMs > 0 && seconds != null) abs(seconds - q.durationMs / 1000.0) else 0.0

    private val isrcShape = Regex("""[A-Z]{2}[A-Z0-9]{3}\d{7}""")

    fun isrcOf(raw: String?): String? =
        raw
            ?.trim()
            ?.uppercase(Locale.ROOT)
            ?.replace("-", "")
            ?.takeIf { isrcShape.matches(it) }

    private fun ttml(document: String?): List<LyricsLine>? {
        if (document == null || !document.contains("<tt", ignoreCase = true)) return null
        return WordLyrics.parse(document).takeIf { it.isNotEmpty() }
    }

    private suspend fun lrcRed(
        q: LyricsQuery,
        docs: Documents,
    ): List<LyricsLine>? {
        val known = q.isrc
        if (known != null) ttml(docs.get("https://lrc.red/s/$known.ttml"))?.let { return it }
        val body = LyricsHttp.get("https://lrc.red/search.json?q=${enc("${q.title} ${q.lead}")}") ?: return null
        val hits = JSONObject(body).optJSONArray("hits") ?: return null
        val best =
            (0 until hits.length())
                .map { hits.getJSONObject(it) }
                .filter { h ->
                    isrcOf(h.optString("isrc")) != null &&
                        sameRecording(
                            q,
                            h.optString("title").ifBlank { null },
                            h.optString("artist").ifBlank { null },
                            h.optDouble("duration", Double.NaN).takeUnless { it.isNaN() },
                            3.0,
                        )
                }.minByOrNull { distance(q, it.optDouble("duration", Double.NaN).takeUnless { d -> d.isNaN() }) }
                ?: return null
        val isrc = isrcOf(best.optString("isrc"))?.takeIf { it != known } ?: return null
        return ttml(docs.get("https://lrc.red/s/$isrc.ttml"))
    }

    private suspend fun bini(
        q: LyricsQuery,
        docs: Documents,
    ): List<LyricsLine>? {
        val query =
            if (q.isrc != null) {
                "isrc=${enc(q.isrc)}"
            } else {
                buildString {
                    append("track=").append(enc(q.title))
                    append("&artist=").append(enc(q.lead))
                    if (!q.album.isNullOrBlank()) append("&album=").append(enc(q.album))
                    if (q.seconds > 0) append("&duration=").append(q.seconds)
                }
            }
        val body = LyricsHttp.get("https://lyrics-api.binimum.org/?$query") ?: return null
        val results = JSONObject(body).optJSONArray("results") ?: return null
        val all = (0 until results.length()).map { results.getJSONObject(it) }
        val hit =
            (if (q.isrc != null) {
                all.firstOrNull()
            } else {
                all
                    .filter { h ->
                        sameRecording(
                            q,
                            h.optString("track_name").ifBlank { null },
                            h.optString("artist_name").ifBlank { null },
                            h.optDouble("duration", Double.NaN).takeUnless { it.isNaN() },
                            3.0,
                        )
                    }.minByOrNull { distance(q, it.optDouble("duration", Double.NaN).takeUnless { d -> d.isNaN() }) }
            }) ?: return null
        val url = hit.optString("lyricsUrl").takeIf { it.isNotBlank() } ?: return null
        return ttml(docs.get(url))
    }

    private suspend fun boidu(
        q: LyricsQuery,
        base: String,
    ): List<LyricsLine>? {
        val query =
            buildString {
                append("?s=").append(enc(q.title))
                append("&a=").append(enc(q.lead))
                if (q.seconds > 0) append("&d=").append(q.seconds)
                if (!q.album.isNullOrBlank()) append("&al=").append(enc(q.album))
            }
        val body = LyricsHttp.get(base + query) ?: return null
        return WordLyrics.parseBody(body)
    }

    private suspend fun unison(q: LyricsQuery): List<LyricsLine>? {
        val query =
            buildString {
                append("?song=").append(enc(q.title))
                append("&artist=").append(enc(q.lead))
                if (!q.album.isNullOrBlank()) append("&album=").append(enc(q.album))
                if (q.seconds > 0) append("&duration=").append(q.seconds)
            }
        val body = LyricsHttp.get("https://unison.boidu.dev/lyrics$query") ?: return null
        val root = JSONObject(body)
        if (!root.optBoolean("success", false)) return null
        val data = root.optJSONObject("data") ?: return null
        val text = data.optString("lyrics").takeIf { it.isNotBlank() } ?: return null
        return when {
            data.optString("format").equals("ttml", ignoreCase = true) -> ttml(text)
            data.optString("syncType").equals("plain", ignoreCase = true) -> LyricsRepository.parsePlainLyrics(text)
            else -> LyricsRepository.parseLrc(text).takeIf { it.isNotEmpty() } ?: LyricsRepository.parsePlainLyrics(text)
        }?.takeIf { it.isNotEmpty() }
    }

    private suspend fun lrclib(q: LyricsQuery): List<LyricsLine>? =
        runInterruptible(Dispatchers.IO) { LyricsRepository.lookup(q.track, q.durationMs) }?.lines

    private suspend fun kugou(q: LyricsQuery): List<LyricsLine>? {
        val keyword = "${q.title.stripBrackets()} - ${q.lead.stripBrackets()}"
        val songs =
            LyricsHttp
                .get(
                    "https://mobileservice.kugou.com/api/v3/search/song?version=9108&plat=0&pagesize=8&showtype=0&keyword=${enc(keyword)}",
                )?.let { JSONObject(it).optJSONObject("data")?.optJSONArray("info") }
        val hashes =
            songs
                ?.let { arr -> (0 until arr.length()).map { arr.getJSONObject(it) } }
                .orEmpty()
                .filter { s ->
                    sameRecording(q, s.optString("songname").ifBlank { null }, s.optString("singername").ifBlank { null }, s.optDouble("duration", Double.NaN).takeUnless { it.isNaN() }, 8.0)
                }.sortedBy { distance(q, it.optDouble("duration", Double.NaN).takeUnless { d -> d.isNaN() }) }
                .map { it.optString("hash") }
                .filter { it.isNotBlank() }

        var candidate: Pair<String, String>? = null
        for (hash in hashes) {
            candidate = kugouCandidates("hash=${enc(hash)}").firstOrNull()?.let { it.optString("id") to it.optString("accesskey") }
            if (candidate != null) break
        }
        if (candidate == null) {
            val byKeyword = "keyword=${enc(keyword)}" + if (q.seconds > 0) "&duration=${q.seconds * 1000}" else ""
            candidate =
                kugouCandidates(byKeyword)
                    .firstOrNull { c ->
                        val ms = c.optDouble("duration", Double.NaN)
                        ms.isNaN() || q.durationMs <= 0 || abs(ms - q.durationMs) <= 8_000.0
                    }?.let { it.optString("id") to it.optString("accesskey") }
        }
        val (id, key) = candidate?.takeIf { it.first.isNotBlank() && it.second.isNotBlank() } ?: return null
        val body =
            LyricsHttp.get(
                "https://lyrics.kugou.com/download?fmt=lrc&charset=utf8&client=pc&ver=1&id=${enc(id)}&accesskey=${enc(key)}",
            ) ?: return null
        val encoded = JSONObject(body).optString("content").takeIf { it.isNotBlank() } ?: return null
        val lrc = String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
        return LyricsRepository.parseLrc(lrc).takeIf { it.isNotEmpty() }
    }

    private suspend fun kugouCandidates(query: String): List<JSONObject> {
        val body = LyricsHttp.get("https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&$query") ?: return emptyList()
        val arr = JSONObject(body).optJSONArray("candidates") ?: return emptyList()
        return (0 until arr.length()).map { arr.getJSONObject(it) }
    }

    private suspend fun netease(q: LyricsQuery): List<LyricsLine>? {
        val headers = mapOf("Referer" to "https://music.163.com", "Cookie" to "appver=2.0.2")
        val keyword = "${q.title.stripBrackets()} ${q.lead.stripBrackets()}"
        val search =
            LyricsHttp.get("https://music.163.com/api/search/get?s=${enc(keyword)}&type=1&limit=6&offset=0", headers)
                ?: return null
        val songs = JSONObject(search).optJSONObject("result")?.optJSONArray("songs") ?: return null
        val song =
            (0 until songs.length())
                .map { songs.getJSONObject(it) }
                .filter { s ->
                    val artists = s.optJSONArray("artists")
                    val names = artists?.let { a -> (0 until a.length()).joinToString(", ") { a.getJSONObject(it).optString("name") } }
                    val seconds = s.optDouble("duration", Double.NaN).takeUnless { it.isNaN() }?.div(1000.0)
                    sameRecording(q, s.optString("name").ifBlank { null }, names, seconds, 4.0)
                }.minByOrNull { distance(q, it.optDouble("duration", Double.NaN).takeUnless { d -> d.isNaN() }?.div(1000.0)) }
                ?: return null
        val lyric =
            LyricsHttp.get("https://music.163.com/api/song/lyric?id=${song.optLong("id")}&lv=1&kv=1&tv=-1", headers)
                ?: return null
        val root = JSONObject(lyric)
        if (root.optBoolean("nolyric", false) || root.optBoolean("uncollected", false)) return null
        val lrc = root.optJSONObject("lrc")?.optString("lyric")?.takeIf { it.isNotBlank() } ?: return null
        return LyricsRepository.parseLrc(lrc).takeIf { it.isNotEmpty() }
    }

    private suspend fun lyricsOvh(q: LyricsQuery): List<LyricsLine>? {
        fun segment(v: String) = enc(v).replace("+", "%20")
        val body = LyricsHttp.get("https://api.lyrics.ovh/v1/${segment(q.lead)}/${segment(q.title)}") ?: return null
        val text =
            JSONObject(body)
                .optString("lyrics")
                .replace("\r\n", "\n")
                .lines()
                .dropWhile { it.isBlank() || it.startsWith("Paroles de la chanson", ignoreCase = true) }
                .joinToString("\n")
                .trim()
        if (text.isBlank()) return null
        return LyricsRepository.parsePlainLyrics(text)
    }

    private fun String.stripBrackets() = replace(Regex("""[(（\[].*?[)）\]]"""), "").trim().ifBlank { this }

    private fun enc(v: String) = URLEncoder.encode(v, "UTF-8")

    private class Documents {
        private val inFlight = ConcurrentHashMap<String, Deferred<String?>>()

        suspend fun get(url: String): String? =
            inFlight.computeIfAbsent(url) { scope.async { LyricsHttp.get(url, accept = "*/*") } }.await()

        fun cancel() = inFlight.values.forEach { it.cancel() }
    }
}

internal object LyricsHttp {
    private const val USER_AGENT = "Gamut/1.0 (Android)"

    suspend fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        accept: String = "application/json",
    ): String? = runInterruptible(Dispatchers.IO) { blockingGet(url, headers, accept) }

    private fun blockingGet(
        url: String,
        headers: Map<String, String>,
        accept: String,
    ): String? {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", accept)
            headers.forEach { (k, v) -> connection.setRequestProperty(k, v) }
            connection.connectTimeout = 4000
            connection.readTimeout = 7000
            when (val code = connection.responseCode) {
                200 -> connection.inputStream.bufferedReader().use { it.readText() }
                in 400..499 -> null
                else -> throw IOException("HTTP $code")
            }
        } finally {
            connection.disconnect()
        }
    }
}

internal fun FoundLyrics.toRaw(): String =
    if (tier == LyricsTier.Plain) {
        lines.joinToString("\n") { it.text }
    } else {
        lines.joinToString("\n") { "[${lrcStamp(it.timestampMs)}]${it.text}" }
    }

private fun lrcStamp(ms: Long): String =
    String.format(Locale.ROOT, "%02d:%02d.%02d", ms / 60_000, (ms % 60_000) / 1000, (ms % 1000) / 10)
