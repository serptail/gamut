package com.gamut.core.network

import com.gamut.core.common.TextMatch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal data class CommunityEntry(
    val song: String,
    val artist: String,
    val album: String,
    val url: String,
)

internal fun parseCommunityIndex(root: JsonElement?): List<CommunityEntry> {
    val items = (root as? JsonObject)?.get("items") as? JsonArray ?: return emptyList()
    return items.mapNotNull { element ->
        val line = element as? JsonObject ?: return@mapNotNull null
        CommunityEntry(
            song = line.field("song") ?: return@mapNotNull null,
            artist = line.field("artist") ?: return@mapNotNull null,
            album = line.field("album").orEmpty(),
            url = line.field("url")?.takeIf { it.startsWith("https://") } ?: return@mapNotNull null,
        )
    }
}

private fun JsonObject.field(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

private const val MIN_CONTAINED_TITLE = 4

internal fun pickCommunityEntry(
    entries: List<CommunityEntry>,
    title: String,
    artist: String,
    album: String?,
): CommunityEntry? {
    val wantTitle = titleKey(title)
    val wantAlbum = album?.takeIf { it.isNotBlank() }
    val sameArtist = entries.filter { artistMatches(artist, it.artist) }

    var best: CommunityEntry? = null
    var bestScore = 0
    for (entry in sameArtist) {
        val score = songScore(wantTitle, wantAlbum, entry)
        if (score > bestScore) {
            best = entry
            bestScore = score
        }
    }
    if (best != null) return best

    if (wantAlbum == null) return null
    return sameArtist.firstOrNull { it.album.isNotBlank() && isExactAlbumName(wantAlbum, it.album) }
}

private fun songScore(
    wantTitle: String,
    wantAlbum: String?,
    entry: CommunityEntry,
): Int {
    val song = titleKey(entry.song)
    val titleScore =
        when {
            song.isBlank() || wantTitle.isBlank() -> 0
            song == wantTitle -> 2
            minOf(song.length, wantTitle.length) >= MIN_CONTAINED_TITLE &&
                (containsWords(song, wantTitle) || containsWords(wantTitle, song)) &&
                derivativeTags(song) == derivativeTags(wantTitle) -> 1
            else -> 0
        }
    if (titleScore == 0) return 0

    val albumScore =
        when {
            wantAlbum == null || entry.album.isBlank() -> 0
            isExactAlbumName(wantAlbum, entry.album) -> 2
            albumNameMatches(wantAlbum, entry.album) -> 1
            else -> return 0
        }
    return titleScore * 10 + albumScore
}

private fun containsWords(
    haystack: String,
    needle: String,
): Boolean = " $haystack ".contains(" $needle ")

private fun derivativeTags(key: String): Set<String> = TextMatch.toks(key) intersect TextMatch.DERIVATIVE
