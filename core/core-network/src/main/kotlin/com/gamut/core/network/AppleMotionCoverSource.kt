package com.gamut.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.util.Base64
import android.util.Log
import com.gamut.core.common.TextMatch
import com.gamut.core.model.MotionCover
import com.gamut.core.model.MotionCoverProvider
import com.gamut.core.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Singleton
class AppleMotionCoverSource
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        @Named("apple") private val client: OkHttpClient,
        private val prefs: MotionCoverPreferences,
    ) : MotionCoverProvider {
        private val json = Json { ignoreUnknownKeys = true }
        private val cache = ConcurrentHashMap<String, Cached>()
        private val tokenLock = Mutex()

        private val webClient by lazy { client.newBuilder().cache(null).build() }

        @Volatile private var token: AmpToken? = null

        private data class Cached(
            val cover: MotionCover?,
            val expiresAtMs: Long,
        )

        override suspend fun resolve(track: Track): MotionCover? {
            if (!prefs.enabled.value) return null
            val artist = TextMatch.primaryArtist(track.artist)
            if (artist.isBlank() || track.title.isBlank()) return null

            val key = "$artist|${TextMatch.norm(track.album ?: track.title)}"
            cache[key]?.takeIf { it.expiresAtMs > now() }?.let { return it.cover }
            if (prefs.wifiOnly.value && isMetered()) return null

            return try {
                val cover = withContext(Dispatchers.IO) { lookup(track) }
                cache[key] = Cached(cover, now() + if (cover != null) HIT_TTL_MS else MISS_TTL_MS)
                cover
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "motion cover lookup failed for ${track.title}: ${e.message}")
                null
            }
        }

        private suspend fun lookup(track: Track): MotionCover? {
            val storefront = storefront()
            val album = track.album?.takeIf { it.isNotBlank() }

            val albums: List<AmpAlbum> =
                if (album != null) {
                    parseSearchAlbums(
                        amp(
                            "/v1/catalog/$storefront/search",
                            "term" to "${track.artist} $album",
                            "types" to "albums",
                            "limit" to "5",
                            "extend" to "editorialVideo",
                        ),
                    )
                } else {
                    val songs =
                        parseSearchSongs(
                            amp(
                                "/v1/catalog/$storefront/search",
                                "term" to "${track.artist} ${track.title}",
                                "types" to "songs",
                                "limit" to "5",
                                "include" to "albums",
                            ),
                        )
                    val albumId =
                        songs.firstOrNull { songMatches(track, it) }?.albumId ?: return null
                    return fetchAlbum(storefront, albumId)?.motionUrl?.let(::MotionCover)
                }

            val best = albums.firstOrNull { albumMatches(album, track.artist, it) } ?: return null
            best.motionUrl?.let { return MotionCover(it) }
            return fetchAlbum(storefront, best.id)?.motionUrl?.let(::MotionCover)
        }

        private suspend fun fetchAlbum(
            storefront: String,
            id: String,
        ): AmpAlbum? =
            parseAlbums(
                amp("/v1/catalog/$storefront/albums/$id", "extend" to "editorialVideo"),
            ).firstOrNull()

        private suspend fun amp(
            path: String,
            vararg query: Pair<String, String>,
        ): JsonElement? {
            val url =
                "$AMP_BASE$path".toHttpUrl().newBuilder().apply { query.forEach { (k, v) -> addQueryParameter(k, v) } }.build()
            var rejected: String? = null
            repeat(2) {
                val bearer = token(rejected) ?: return null
                val request =
                    Request
                        .Builder()
                        .url(url)
                        .header("Authorization", "Bearer ${bearer.value}")
                        .header("Origin", WEB_ORIGIN)
                        .header("Referer", "$WEB_ORIGIN/")
                        .header("User-Agent", WEB_USER_AGENT)
                        .build()
                client.newCall(request).await().use { response ->
                    when {
                        response.code == 401 || response.code == 403 -> {
                            rejected = bearer.value
                            token = null
                        }
                        !response.isSuccessful -> return null
                        else -> return json.parseToJsonElement(response.body?.string().orEmpty())
                    }
                }
            }
            return null
        }

        private suspend fun token(rejected: String?): AmpToken? =
            tokenLock.withLock {
                token?.takeIf { it.value != rejected && it.expiresAtEpochSeconds > nowSeconds() + 60 }?.let { return it }
                fetchToken(rejected).also { token = it }
            }

        private suspend fun fetchToken(rejected: String?): AmpToken? {
            val page = getText("$WEB_ORIGIN/us/new") ?: return null
            findAmpToken(page, nowSeconds(), rejected, json, ::decodeBase64Url)?.let { return it }

            val scripts =
                SCRIPT_SRC
                    .findAll(page)
                    .map { it.groupValues[1] }
                    .map { if (it.startsWith("/")) "$WEB_ORIGIN$it" else it }
                    .filter { it.startsWith("$WEB_ORIGIN/") && it.contains("/assets/") }
                    .distinct()
                    .take(MAX_SCRIPTS)
            for (src in scripts) {
                val body = getText(src) ?: continue
                findAmpToken(body, nowSeconds(), rejected, json, ::decodeBase64Url)?.let { return it }
            }
            return null
        }

        private suspend fun getText(url: String): String? {
            val request = Request.Builder().url(url).header("User-Agent", WEB_USER_AGENT).build()
            return webClient.newCall(request).await().use { if (it.isSuccessful) it.body?.string() else null }
        }

        private fun storefront(): String =
            Locale
                .getDefault()
                .country
                .lowercase(Locale.ROOT)
                .takeIf { it.length == 2 } ?: "us"

        private fun isMetered(): Boolean =
            context.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered ?: false

        private fun now() = System.currentTimeMillis()

        private fun nowSeconds() = now() / 1_000L

        private companion object {
            const val TAG = "GamutMotionCover"
            const val AMP_BASE = "https://amp-api.music.apple.com"
            const val WEB_ORIGIN = "https://music.apple.com"
            const val WEB_USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0 Mobile Safari/537.36"
            const val HIT_TTL_MS = 24L * 60 * 60 * 1000
            const val MISS_TTL_MS = 6L * 60 * 60 * 1000
            const val MAX_SCRIPTS = 5
            val SCRIPT_SRC = Regex("""<script\b[^>]*\bsrc=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        }
    }

private fun decodeBase64Url(segment: String): String =
    String(Base64.decode(segment, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP), Charsets.UTF_8)

internal fun albumMatches(
    trackAlbum: String?,
    trackArtist: String,
    candidate: AmpAlbum,
): Boolean {
    val wanted = albumKey(trackAlbum.orEmpty())
    val got = albumKey(candidate.name)
    if (wanted.length < 2 || got.length < 2) return false
    val nameOk = wanted == got || wanted.startsWith(got) || got.startsWith(wanted)
    return nameOk && artistMatches(trackArtist, candidate.artist)
}

internal fun songMatches(
    track: Track,
    song: AmpSong,
): Boolean {
    val wanted = TextMatch.norm(track.title)
    val got = TextMatch.norm(song.title)
    return wanted.length >= 2 && (wanted == got || wanted.startsWith(got) || got.startsWith(wanted)) &&
        artistMatches(track.artist, song.artist)
}

private fun artistMatches(
    wantedArtist: String,
    candidateArtist: String,
): Boolean {
    val wanted = TextMatch.primaryArtist(wantedArtist)
    val got = TextMatch.norm(candidateArtist)
    return wanted.isNotBlank() && got.isNotBlank() && (got.contains(wanted) || wanted.contains(got))
}

private fun albumKey(name: String): String =
    TextMatch
        .norm(name)
        .removeSuffix(" single")
        .removeSuffix(" ep")
        .trim()

private suspend fun Call.await(): Response =
    suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { runCatching { cancel() } }
        enqueue(
            object : Callback {
                override fun onFailure(
                    call: Call,
                    e: IOException,
                ) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(
                    call: Call,
                    response: Response,
                ) {
                    if (cont.isActive) cont.resume(response) else response.close()
                }
            },
        )
    }
