package com.gamut.core.player.auto

import com.gamut.core.model.Track
import com.gamut.core.model.VideoStill
import kotlin.random.Random

object AutoQueues {
    fun shuffled(
        tracks: List<Track>,
        random: Random = Random.Default,
    ): List<Track> = tracks.shuffled(random)
}

object AutoArt {
    fun reachable(url: String?): String? {
        val trimmed = (VideoStill.candidates(url).firstOrNull() ?: url)?.trim().orEmpty()
        val lower = trimmed.lowercase()
        return trimmed.takeIf { lower.startsWith("https://") || lower.startsWith("http://") }
    }

    fun gridWorthy(covers: List<String?>): Boolean {
        if (covers.size < 2) return false
        return covers.count { reachable(it) != null } * 2 >= covers.size
    }
}
