package com.gamut.core.network

import com.gamut.core.model.PlayCount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Locale
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

data class YtmArtistSuggestion(
    val name: String,
    val imageUrl: String?,
)

data class YtmSongSuggestion(
    val title: String,
    val artist: String,
    val imageUrl: String?,
    val explicit: Boolean,
    val videoId: String? = null,
)

data class YtmVideoSuggestion(
    val videoId: String,
    val title: String,
    val artist: String,
    val plays: String?,
)

data class YtmAlbumSuggestion(
    val title: String,
    val artist: String,
    val imageUrl: String?,
)

data class YtmSuggestions(
    val completions: List<String> = emptyList(),
    val artists: List<YtmArtistSuggestion> = emptyList(),
    val songs: List<YtmSongSuggestion> = emptyList(),
    val albums: List<YtmAlbumSuggestion> = emptyList(),
    val videos: List<YtmVideoSuggestion> = emptyList(),
) {
    val isEmpty: Boolean
        get() = completions.isEmpty() && artists.isEmpty() && songs.isEmpty() && albums.isEmpty() && videos.isEmpty()
}

/**
 * Calls `music/get_search_suggestions` directly. The response is structured JSON, so non-Latin text
 * (Arabic, CJK, Cyrillic…) arrives intact, which the NewPipe extractor's HTML-escaped strings do not.
 * The same call carries entity cards, so no second request is needed for them, and YouTube Music
 * has far better coverage of regional catalogues than Deezer does.
 */
@Singleton
class YoutubeMusicSuggestions
    @Inject
    constructor(
        @Named("youtube") private val client: OkHttpClient,
    ) {
        /** Null on any network or parse failure, so callers can fall back to another source. */
        suspend fun fetch(input: String): YtmSuggestions? =
            withContext(Dispatchers.IO) {
                try {
                    val locale = Locale.getDefault()
                    val body =
                        buildJsonObject {
                            putJsonObject("context") {
                                putJsonObject("client") {
                                    put("clientName", "WEB_REMIX")
                                    put("clientVersion", CLIENT_VERSION)
                                    put("hl", locale.toLanguageTag())
                                    if (locale.country.isNotEmpty()) put("gl", locale.country)
                                }
                            }
                            put("input", input)
                        }.toString()
                    val request =
                        Request
                            .Builder()
                            .url(ENDPOINT)
                            .header("User-Agent", USER_AGENT)
                            .header("Origin", ORIGIN)
                            .header("Referer", "$ORIGIN/")
                            .header("X-Origin", ORIGIN)
                            .post(body.toRequestBody(JSON))
                            .build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@use null
                        val text = response.body?.string() ?: return@use null
                        parse(Json.parseToJsonElement(text))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }

        companion object {
            private const val ORIGIN = "https://music.youtube.com"
            private const val ENDPOINT = "$ORIGIN/youtubei/v1/music/get_search_suggestions?prettyPrint=false"
            private const val CLIENT_VERSION = "1.20250101.01.00"
            private const val USER_AGENT =
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"
            private val JSON = "application/json".toMediaType()
            private const val MAX_PER_KIND = 5
            private const val ARTIST_PAGE = "MUSIC_PAGE_TYPE_ARTIST"
            private const val ALBUM_PAGE = "MUSIC_PAGE_TYPE_ALBUM"
            private const val AUDIO_TRACK = "MUSIC_VIDEO_TYPE_ATV"
            private const val PODCAST = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE"

            internal fun parse(root: JsonElement): YtmSuggestions {
                val completions = ArrayList<String>()
                val artists = ArrayList<YtmArtistSuggestion>()
                val songs = ArrayList<YtmSongSuggestion>()
                val albums = ArrayList<YtmAlbumSuggestion>()
                val videos = ArrayList<YtmVideoSuggestion>()

                fun JsonElement?.obj() = this as? JsonObject

                fun JsonObject.str(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull

                fun walk(node: JsonElement) {
                    when (node) {
                        is JsonObject -> {
                            node["searchSuggestionRenderer"].obj()?.let { r ->
                                val query =
                                    r["navigationEndpoint"].obj()?.get("searchEndpoint").obj()?.str("query")
                                        ?: runs(r["suggestion"].obj())
                                if (!query.isNullOrBlank()) completions += query
                            }
                            node["musicResponsiveListItemRenderer"].obj()?.let { r ->
                                entity(r, artists, songs, albums, videos)
                            }
                            node.values.forEach(::walk)
                        }

                        is JsonArray -> node.forEach(::walk)

                        else -> Unit
                    }
                }
                walk(root)
                return YtmSuggestions(
                    completions = completions.distinct(),
                    artists = artists.distinctBy { it.name.lowercase() }.take(MAX_PER_KIND),
                    songs = songs.distinctBy { (it.title + it.artist).lowercase() }.take(MAX_PER_KIND),
                    albums = albums.distinctBy { (it.title + it.artist).lowercase() }.take(MAX_PER_KIND),
                    videos = videos.distinctBy { it.videoId }.take(MAX_PER_KIND),
                )
            }

            private fun runs(text: JsonObject?): String? =
                (text?.get("runs") as? JsonArray)
                    ?.mapNotNull { ((it as? JsonObject)?.get("text") as? JsonPrimitive)?.contentOrNull }
                    ?.joinToString("")
                    ?.takeIf { it.isNotBlank() }

            private fun column(
                renderer: JsonObject,
                index: Int,
            ): String? =
                runs(
                    (((renderer["flexColumns"] as? JsonArray)?.getOrNull(index) as? JsonObject)
                        ?.get("musicResponsiveListItemFlexColumnRenderer") as? JsonObject)
                        ?.get("text") as? JsonObject,
                )

            private fun thumbnail(renderer: JsonObject): String? {
                val thumbs =
                    (((renderer["thumbnail"] as? JsonObject)?.get("musicThumbnailRenderer") as? JsonObject)
                        ?.get("thumbnail") as? JsonObject)
                        ?.get("thumbnails") as? JsonArray ?: return null
                return thumbs
                    .mapNotNull { it as? JsonObject }
                    .maxByOrNull { (it["width"] as? JsonPrimitive)?.intOrNull ?: 0 }
                    ?.let { (it["url"] as? JsonPrimitive)?.contentOrNull }
                    ?.let(::upscaledYoutubeArtistImage)
            }

            private fun entity(
                r: JsonObject,
                artists: MutableList<YtmArtistSuggestion>,
                songs: MutableList<YtmSongSuggestion>,
                albums: MutableList<YtmAlbumSuggestion>,
                videos: MutableList<YtmVideoSuggestion>,
            ) {
                val title = column(r, 0) ?: return
                val parts = (column(r, 1) ?: "").split('\u2022').map { it.trim() }.filter { it.isNotEmpty() }
                val nav = r["navigationEndpoint"] as? JsonObject
                val browse = nav?.get("browseEndpoint") as? JsonObject
                val pageType =
                    (((browse?.get("browseEndpointContextSupportedConfigs") as? JsonObject)
                        ?.get("browseEndpointContextMusicConfig") as? JsonObject)
                        ?.get("pageType") as? JsonPrimitive)?.contentOrNull
                val image = thumbnail(r)
                when {
                    pageType == ARTIST_PAGE -> artists += YtmArtistSuggestion(title, image)

                    pageType == ALBUM_PAGE -> albums += YtmAlbumSuggestion(title, parts.getOrNull(1).orEmpty(), image)

                    nav?.get("watchEndpoint") != null -> {
                        val watch = nav["watchEndpoint"] as JsonObject
                        val videoType =
                            (((watch["watchEndpointMusicSupportedConfigs"] as? JsonObject)
                                ?.get("watchEndpointMusicConfig") as? JsonObject)
                                ?.get("musicVideoType") as? JsonPrimitive)?.contentOrNull
                        if (videoType == PODCAST) return
                        val videoId = (watch["videoId"] as? JsonPrimitive)?.contentOrNull?.takeIf(::isValidYoutubeVideoId)
                        if (videoType != null && videoType != AUDIO_TRACK) {
                            if (videoId != null) {
                                videos += YtmVideoSuggestion(videoId, title, videoArtist(r, parts), plays = parts.lastOrNull(PlayCount::matches))
                            }
                            return
                        }
                        // The subtitle reads "<kind> • <artist> • <plays>"; the kind word is localised, so it is skipped by position.
                        val artist = parts.getOrNull(1) ?: return
                        songs += YtmSongSuggestion(title, artist, image, explicit = hasExplicitBadge(r), videoId = videoId)
                    }
                }
            }

            private fun videoArtist(
                r: JsonObject,
                parts: List<String>,
            ): String {
                val runs =
                    (((((r["flexColumns"] as? JsonArray)?.getOrNull(1) as? JsonObject)
                        ?.get("musicResponsiveListItemFlexColumnRenderer") as? JsonObject)
                        ?.get("text") as? JsonObject)
                        ?.get("runs") as? JsonArray)
                        .orEmpty()
                val linked =
                    runs
                        .mapNotNull { it as? JsonObject }
                        .filter { (it["navigationEndpoint"] as? JsonObject)?.get("browseEndpoint") != null }
                        .mapNotNull { (it["text"] as? JsonPrimitive)?.contentOrNull?.trim() }
                        .filter { it.isNotEmpty() }
                if (linked.isNotEmpty()) return linked.joinToString(", ")
                return parts.drop(1).firstOrNull { !PlayCount.matches(it) }.orEmpty()
            }

            private fun hasExplicitBadge(r: JsonObject): Boolean = r["badges"].toString().contains("MUSIC_EXPLICIT_BADGE")
        }
    }
