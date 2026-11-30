package com.gamut.core.network

import com.gamut.core.common.TextMatch
import com.gamut.core.model.MotionCover
import com.gamut.core.model.Track
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
class TidalMotionCoverSource
    @Inject
    constructor(
        @Named("tidal") private val client: OkHttpClient,
    ) : MotionCoverSource {
        private val json = Json { ignoreUnknownKeys = true }

        private val countryCode: String by lazy {
            Locale
                .getDefault()
                .country
                .takeIf { it.length == 2 }
                ?.uppercase(Locale.ROOT) ?: "US"
        }

        override val name: String = "tidal"

        override suspend fun find(track: Track): MotionCover? {
            val artist = cleanSearchTerm(track.artist)
            val album = track.album?.let(::cleanSearchTerm)?.takeIf { it.isNotBlank() }

            if (album != null) {
                findByAlbum(track, artist, album)?.let { return it }
            }
            return findByTrack(track, artist)
        }

        private suspend fun findByAlbum(
            track: Track,
            artist: String,
            album: String,
        ): MotionCover? {
            val albums = parseTidalAlbums(search("$artist $album", "ALBUMS"))
            return rankAlbumCandidates(
                wantedAlbum = album,
                wantedArtist = track.artist,
                candidates = albums,
                name = { it.title },
                artists = { it.artists },
                hasVideo = { tidalVideoUrl(it.videoCover) != null },
            ).firstNotNullOfOrNull { tidalVideoUrl(it.videoCover) }
                ?.let { MotionCover(videoUrl = it) }
        }

        private suspend fun findByTrack(
            track: Track,
            artist: String,
        ): MotionCover? {
            val title = cleanSearchTerm(track.title)
            val tracks = parseTidalTracks(search("$artist $title", "TRACKS"))
            val wantedTitle = TextMatch.norm(title)
            return tracks
                .asSequence()
                .filter { TextMatch.norm(it.title) == wantedTitle && artistMatchesAny(track.artist, it.artists) }
                .mapNotNull { tidalVideoUrl(it.album?.videoCover) }
                .firstOrNull()
                ?.let { MotionCover(videoUrl = it) }
        }

        private suspend fun search(
            query: String,
            type: String,
        ): JsonElement? {
            val url =
                SEARCH
                    .toHttpUrl()
                    .newBuilder()
                    .addQueryParameter("query", query)
                    .addQueryParameter("types", type)
                    .addQueryParameter("limit", "10")
                    .addQueryParameter("countryCode", countryCode)
                    .build()
            val request =
                Request
                    .Builder()
                    .url(url)
                    .header("X-Tidal-Token", EMBED_TOKEN)
                    .header("User-Agent", USER_AGENT)
                    .build()
            val body = client.newCall(request).await().use { if (it.isSuccessful) it.body?.string() else null }
            return body?.let { runCatching { json.parseToJsonElement(it) }.getOrNull() }
        }

        private companion object {
            const val SEARCH = "https://api.tidal.com/v1/search"

            const val EMBED_TOKEN = "vNVdglQOjFJJGG2U"
            const val USER_AGENT =
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0 Mobile Safari/537.36"
        }
    }

internal data class TidalAlbum(
    val title: String,
    val artists: List<String>,
    val videoCover: String?,
)

internal data class TidalTrack(
    val title: String,
    val artists: List<String>,
    val album: TidalAlbum?,
)

internal fun parseTidalAlbums(root: JsonElement?): List<TidalAlbum> =
    items(root, "albums").mapNotNull { it.toTidalAlbum(fallbackArtists = emptyList()) }

internal fun parseTidalTracks(root: JsonElement?): List<TidalTrack> =
    items(root, "tracks").mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        val title = o["title"].text() ?: return@mapNotNull null
        val artists = o.artistNames()
        TidalTrack(
            title = title,
            artists = artists,
            album = (o["album"] as? JsonObject)?.toTidalAlbum(fallbackArtists = artists),
        )
    }

internal fun tidalVideoUrl(videoCover: String?): String? {
    val id = videoCover?.trim().orEmpty()
    if (!COVER_ID.matches(id)) return null
    return "https://resources.tidal.com/videos/${id.replace('-', '/')}/1280x1280.mp4"
}

private val COVER_ID = Regex("^[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}$")

private fun items(
    root: JsonElement?,
    section: String,
): JsonArray =
    ((root as? JsonObject)?.get(section) as? JsonObject)?.get("items") as? JsonArray ?: JsonArray(emptyList())

private fun JsonElement.toTidalAlbum(fallbackArtists: List<String>): TidalAlbum? {
    val o = this as? JsonObject ?: return null
    val title = o["title"].text() ?: return null
    return TidalAlbum(
        title = title,
        artists = o.artistNames().ifEmpty { fallbackArtists },
        videoCover = o["videoCover"].text()?.takeIf { it.isNotBlank() },
    )
}

private fun JsonObject.artistNames(): List<String> {
    val many =
        (this["artists"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.get("name").text() }
            .orEmpty()
    if (many.isNotEmpty()) return many
    return listOfNotNull((this["artist"] as? JsonObject)?.get("name").text())
}

private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.contentOrNull
