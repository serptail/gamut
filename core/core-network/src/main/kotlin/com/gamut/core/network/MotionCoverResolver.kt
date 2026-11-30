package com.gamut.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import com.gamut.core.common.TextMatch
import com.gamut.core.model.MotionCover
import com.gamut.core.model.MotionCoverProvider
import com.gamut.core.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

interface MotionCoverSource {
    val name: String

    suspend fun find(track: Track): MotionCover?
}

@Singleton
class MotionCoverResolver
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val prefs: MotionCoverPreferences,
        apple: AppleMotionCoverSource,
        tidal: TidalMotionCoverSource,
    ) : MotionCoverProvider {
        private val sources: List<MotionCoverSource> = listOf(apple, tidal)
        private val cache = ConcurrentHashMap<String, Cached>()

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

            return withContext(Dispatchers.IO) { lookUp(track, key) }
        }

        private suspend fun lookUp(
            track: Track,
            key: String,
        ): MotionCover? {
            var unreachable = false
            for (source in sources) {
                try {
                    val cover = source.find(track)
                    if (cover != null) {
                        cache[key] = Cached(cover, now() + HIT_TTL_MS)
                        return cover
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    unreachable = true
                    Log.w(TAG, "${source.name} motion cover lookup failed for ${track.title}: ${e.message}")
                }
            }
            if (!unreachable) cache[key] = Cached(null, now() + MISS_TTL_MS)
            return null
        }

        private fun isMetered(): Boolean =
            context.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered ?: false

        private fun now() = System.currentTimeMillis()

        private companion object {
            const val TAG = "GamutMotionCover"
            const val HIT_TTL_MS = 24L * 60 * 60 * 1000
            const val MISS_TTL_MS = 6L * 60 * 60 * 1000
        }
    }
