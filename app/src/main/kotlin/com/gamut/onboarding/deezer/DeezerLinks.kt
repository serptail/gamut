package com.gamut.onboarding.deezer

import com.gamut.onboarding.importer.ImportTrack
import com.gamut.onboarding.importer.MiniJson

object DeezerLinks {
    enum class Kind(
        val path: String,
    ) {
        Playlist("playlist"),
        Album("album"),
    }

    data class Ref(
        val kind: Kind,
        val id: String,
    ) {
        val apiUrl: String get() = "$API/${kind.path}/$id"

        fun tracksUrl(index: Int): String = "$API/${kind.path}/$id/tracks?limit=$PAGE_SIZE&index=$index"
    }

    class Header(
        val name: String?,
        val trackCount: Int?,
    )

    class Page(
        val tracks: List<ImportTrack>,
        val total: Int?,
        val rawCount: Int,
    )

    const val PAGE_SIZE = 100
    private const val API = "https://api.deezer.com"

    private val WEB_LINK =
        Regex(
            """https?://(?:www\.|m\.|api\.)?deezer\.com/(?:[a-z]{2}(?:-[a-z]{2})?/)?(playlist|album)/(\d+)""",
            RegexOption.IGNORE_CASE,
        )
    private val SHORT_LINK =
        Regex(
            """https?://(?:link\.deezer\.com/s/|deezer\.page\.link/)[A-Za-z0-9]+""",
            RegexOption.IGNORE_CASE,
        )

    fun parse(text: String): List<Ref> {
        val found = LinkedHashMap<String, Ref>()
        WEB_LINK.findAll(text).forEach { m ->
            val kind = if (m.groupValues[1].equals("album", ignoreCase = true)) Kind.Album else Kind.Playlist
            found.putIfAbsent(kind.path + m.groupValues[2], Ref(kind, m.groupValues[2]))
        }
        return found.values.toList()
    }

    fun shortLinks(text: String): List<String> =
        SHORT_LINK
            .findAll(text)
            .map { it.value }
            .distinct()
            .toList()

    fun parseHeader(json: String): Header? {
        val root = parseJson(json) ?: return null
        if (root["error"] != null) return null
        val name = (root["title"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
        val count = ((root["nb_tracks"] ?: (root["tracks"] as? Map<*, *>)?.get("total")) as? Number)?.toInt()
        return Header(name, count)
    }

    fun parseTracks(
        json: String,
        fallbackAlbum: String? = null,
    ): Page? {
        val root = parseJson(json) ?: return null
        if (root["error"] != null) return null
        val rows = root["data"] as? List<*> ?: return null
        val tracks =
            rows.mapNotNull { row ->
                val track = row as? Map<*, *> ?: return@mapNotNull null
                val title = (track["title"] as? String)?.trim().orEmpty()
                if (title.isEmpty()) return@mapNotNull null
                ImportTrack(
                    title = title,
                    artist = ((track["artist"] as? Map<*, *>)?.get("name") as? String).orEmpty().trim(),
                    album =
                        ((track["album"] as? Map<*, *>)?.get("title") as? String)?.trim()?.takeIf { it.isNotEmpty() }
                            ?: fallbackAlbum,
                    durationMs = (track["duration"] as? Number)?.toLong()?.takeIf { it > 0 }?.times(1_000L),
                )
            }
        return Page(tracks, (root["total"] as? Number)?.toInt(), rows.size)
    }

    private fun parseJson(text: String): Map<*, *>? =
        try {
            MiniJson.parse(text) as? Map<*, *>
        } catch (_: Exception) {
            null
        }
}
