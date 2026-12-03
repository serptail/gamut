package com.gamut.core.network

import android.util.Log
import com.gamut.core.model.MotionCover
import com.gamut.core.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
class CommunityMotionCoverSource
    @Inject
    constructor(
        @Named("community") private val client: OkHttpClient,
    ) : MotionCoverSource {
        private val json = Json { ignoreUnknownKeys = true }
        private val refreshLock = Mutex()

        @Volatile private var index: List<CommunityEntry> = emptyList()

        @Volatile private var refreshAfterMs = 0L

        @Volatile private var lastError: String? = null

        override val name: String = "community"

        override suspend fun find(track: Track): MotionCover? {
            val hit = pickCommunityEntry(entries(), track.title, track.artist, track.album) ?: return null
            Log.d(TAG, "community: \"${hit.song}\" by ${hit.artist} matches \"${track.title}\"")
            return MotionCover(videoUrl = hit.url)
        }

        private suspend fun entries(): List<CommunityEntry> {
            if (now() >= refreshAfterMs) refresh()
            return index.ifEmpty { throw IOException("community index unavailable: ${lastError ?: "no usable entries"}") }
        }

        private suspend fun refresh() {
            refreshLock.withLock {
                if (now() < refreshAfterMs) return
                try {
                    val fetched = fetch()
                    if (fetched.isEmpty()) throw IOException("the index had no usable entries")
                    index = fetched
                    lastError = null
                    refreshAfterMs = now() + REFRESH_MS
                    Log.d(TAG, "community index loaded: ${fetched.size} entries")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e.message
                    refreshAfterMs = now() + RETRY_MS
                    Log.w(TAG, "community index refresh failed (${e.message}); keeping ${index.size} entries")
                }
            }
        }

        private suspend fun fetch(): List<CommunityEntry> {
            val request = Request.Builder().url(INDEX_URL).header("User-Agent", USER_AGENT).build()
            val body =
                client.newCall(request).await().use { response ->
                    if (!response.isSuccessful) throw IOException("community index answered HTTP ${response.code}")
                    val size = response.body?.contentLength() ?: -1L
                    if (size > MAX_INDEX_BYTES) throw IOException("community index is $size bytes, over the $MAX_INDEX_BYTES limit")
                    response.body?.string().orEmpty()
                }
            if (body.length > MAX_INDEX_BYTES) throw IOException("community index is over the $MAX_INDEX_BYTES limit")
            return parseCommunityIndex(runCatching { json.parseToJsonElement(body) }.getOrNull())
        }

        private fun now() = System.currentTimeMillis()

        private companion object {
            const val TAG = "GamutMotionCover"

            const val INDEX_URL = "https://vivimusicanvas.mkmdevilmi.workers.dev/canvas.json"
            const val USER_AGENT =
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0 Mobile Safari/537.36"
            const val REFRESH_MS = 30L * 60 * 1000
            const val RETRY_MS = 5L * 60 * 1000
            const val MAX_INDEX_BYTES = 8L * 1024 * 1024
        }
    }
