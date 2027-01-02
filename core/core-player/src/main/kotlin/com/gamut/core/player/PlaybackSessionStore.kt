package com.gamut.core.player

import android.content.Context
import android.util.Log
import com.gamut.core.model.RepeatMode
import com.gamut.core.model.Track
import com.gamut.core.model.withRealArtist
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

internal data class PlaybackSession(
    val tracks: List<Track>,
    val index: Int,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeat: RepeatMode,
) {
    val current: Track? get() = tracks.getOrNull(index)

    companion object {
        const val MAX_TRACKS = 500

        fun capped(
            tracks: List<Track>,
            index: Int,
        ): Pair<List<Track>, Int> {
            if (tracks.size <= MAX_TRACKS) return tracks to index
            val keepBefore = MAX_TRACKS / 4
            val from = (index - keepBefore).coerceIn(0, tracks.size - MAX_TRACKS)
            return tracks.subList(from, from + MAX_TRACKS) to (index - from)
        }
    }
}

internal object PlaybackSessionCodec {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(Track.serializer())

    fun encode(tracks: List<Track>): String = json.encodeToString(serializer, tracks)

    fun decode(text: String): List<Track>? = runCatching { json.decodeFromString(serializer, text).map { it.withRealArtist() } }.getOrNull()
}

@Singleton
class PlaybackSessionStore
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val prefs by lazy { context.getSharedPreferences(FILE, Context.MODE_PRIVATE) }
        private val io =
            Executors.newSingleThreadExecutor { task -> Thread(task, "gamut-session").apply { isDaemon = true } }

        fun warm() {
            io.execute { runCatching { prefs.contains(KEY_QUEUE) } }
        }

        fun saveQueue(
            tracks: List<Track>,
            index: Int,
            shuffle: Boolean,
            repeat: RepeatMode,
        ) {
            if (tracks.isEmpty() || index !in tracks.indices) return
            val (kept, keptIndex) = PlaybackSession.capped(tracks.toList(), index)
            io.execute {
                runCatching {
                    prefs
                        .edit()
                        .putString(KEY_QUEUE, PlaybackSessionCodec.encode(kept))
                        .putInt(KEY_INDEX, keptIndex)
                        .putBoolean(KEY_SHUFFLE, shuffle)
                        .putString(KEY_REPEAT, repeat.name)
                        .apply()
                }.onFailure { Log.w(TAG, "Could not save the queue", it) }
            }
        }

        fun savePosition(
            isrc: String,
            positionMs: Long,
        ) {
            io.execute {
                runCatching {
                    prefs
                        .edit()
                        .putString(KEY_POSITION_ISRC, isrc)
                        .putLong(KEY_POSITION_MS, positionMs.coerceAtLeast(0L))
                        .apply()
                }.onFailure { Log.w(TAG, "Could not save the position", it) }
            }
        }

        internal fun load(): PlaybackSession? =
            runCatching {
                val tracks = prefs.getString(KEY_QUEUE, null)?.let(PlaybackSessionCodec::decode)
                if (tracks.isNullOrEmpty()) return null
                val index = prefs.getInt(KEY_INDEX, 0).coerceIn(0, tracks.lastIndex)
                val position =
                    if (prefs.getString(KEY_POSITION_ISRC, null) == tracks[index].isrc) prefs.getLong(KEY_POSITION_MS, 0L) else 0L
                val repeat = runCatching { RepeatMode.valueOf(prefs.getString(KEY_REPEAT, null).orEmpty()) }.getOrDefault(RepeatMode.OFF)
                PlaybackSession(tracks, index, position.coerceAtLeast(0L), prefs.getBoolean(KEY_SHUFFLE, false), repeat)
            }.onFailure { Log.w(TAG, "Could not read the saved session", it) }.getOrNull()

        private companion object {
            const val FILE = "gamut_playback_session"
            const val TAG = "GamutSession"
            const val KEY_QUEUE = "queue"
            const val KEY_INDEX = "index"
            const val KEY_SHUFFLE = "shuffle"
            const val KEY_REPEAT = "repeat"
            const val KEY_POSITION_ISRC = "position_isrc"
            const val KEY_POSITION_MS = "position_ms"
        }
    }
