package com.gamut.core.player

import android.content.Context
import com.gamut.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

object SoundCheck {
    const val ISRC = "soundcheck:v1"

    private const val FILE_NAME = "sound-check-v1.wav"

    val track: Track =
        Track(
            isrc = ISRC,
            title = "Sound check",
            artist = "Built-in loop",
            durationMs = SoundCheckClip.durationMs,
        )

    fun isSample(track: Track?): Boolean = track?.isrc == ISRC

    private val writing = Mutex()

    suspend fun file(context: Context): File =
        writing.withLock {
            withContext(Dispatchers.IO) {
                val target = File(context.cacheDir, FILE_NAME)
                if (!target.exists() || target.length() != EXPECTED_BYTES) {
                    val bytes = withContext(Dispatchers.Default) { SoundCheckClip.wav() }
                    val part = File(context.cacheDir, "$FILE_NAME.part")
                    part.writeBytes(bytes)
                    target.delete()
                    if (!part.renameTo(target)) {
                        part.copyTo(target, overwrite = true)
                        part.delete()
                    }
                }
                target
            }
        }

    private val EXPECTED_BYTES = 44L + SoundCheckClip.frames.toLong() * 4L
}
