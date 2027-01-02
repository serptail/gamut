package com.gamut.core.model

object VideoStill {
    const val ASPECT = 16f / 9f

    private val ADDRESS = Regex("""^https?://[^/]*(?:ytimg\.com|img\.youtube\.com)/vi(?:_webp)?/([^/?]+)/""")

    fun idOf(url: String?): String? = url?.let { ADDRESS.find(it)?.groupValues?.get(1) }

    fun matches(url: String?): Boolean = idOf(url) != null

    fun candidates(
        url: String?,
        px: Int = HD,
    ): List<String> {
        val id = idOf(url) ?: return emptyList()
        val names = if (px > SMALL) listOf("hq720", "maxresdefault", "mqdefault") else listOf("mqdefault")
        return names.map { "https://i.ytimg.com/vi/$id/$it.jpg" }
    }

    const val HD = 1280
    private const val SMALL = 320
}

val Track.isVideo: Boolean get() = youtubeVideoId != null && VideoStill.matches(albumArtUrl)

object PlayCount {
    private val WORDS =
        listOf(
            "views?", "plays?", "vues?", "lectures?", "\u00E9coutes?", "visualiza\\S+", "visualizzazion\\S+", "reproduc\\S+", "riproduzion\\S+",
            "aufrufe?", "wiedergaben", "weergaven", "visningar", "visninger", "wy\u015Bwietle\\S+", "g\u00F6r\u00FCnt\u00FCleme", "izlenme",
            "\u043F\u0440\u043E\u0441\u043C\u043E\u0442\\S*", "\u043F\u0440\u043E\u0441\u043B\u0443\u0448\\S*",
            "\u0645\u0634\u0627\u0647\u062F\\S*", "\u6B21\u89C2\u770B", "\u6B21\u64AD\u653E", "\u56DE\u8996\u8074", "\uD68C",
        ).joinToString("|")
    private val COUNT = Regex("^\\d[\\d.,\\s\u00A0\u202F]*\\S{0,8}?(?:[\\s\u00A0\u202F]+d['e\u2019])?[\\s\u00A0\u202F]*(?:$WORDS)$", RegexOption.IGNORE_CASE)

    fun matches(text: String): Boolean = COUNT.matches(text.trim())
}

private val DASH = Regex("\\s+[-\u2013\u2014]\\s+")

fun Track.withRealArtist(): Track {
    if (!PlayCount.matches(artist)) return this
    val parts = title.split(DASH, limit = 2)
    return if (parts.size == 2 && parts.all { it.isNotBlank() }) copy(artist = parts[0].trim(), title = parts[1].trim()) else copy(artist = "YouTube")
}
