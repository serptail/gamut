package com.gamut.core.database

import com.gamut.core.model.Track
import com.gamut.core.model.isVideo

private val TITLE_NOISE =
    Regex("""[(\[][^)\]]*\b(official|video|audio|lyrics?|visuali[sz]er|feat|ft|explicit|clean)\b[^)\]]*[)\]]|\s(feat|ft)\.\s.*$""")
private val ARTIST_SPLIT = Regex("""[,;]| & |\sfeat\b|\sft\b""")
private val CHANNEL_SUFFIX = Regex("""\s*-\s*topic$|vevo$""")
private val PUNCTUATION = Regex("""[^\p{L}\p{M}\p{N}]""")

fun List<Track>.distinctSongs(): List<Track> = distinctBy { it.songKey() }

private fun Track.songKey(): String {
    if (isVideo) return isrc
    val lead = artist.lowercase().replace(CHANNEL_SUFFIX, "").split(ARTIST_SPLIT).first().trim()
    val name = title.lowercase().replace(TITLE_NOISE, "").trim().removePrefix("$lead - ")
    val titleKey = name.replace(PUNCTUATION, "")
    return if (titleKey.isEmpty()) isrc else lead.replace(PUNCTUATION, "") + "|" + titleKey
}
