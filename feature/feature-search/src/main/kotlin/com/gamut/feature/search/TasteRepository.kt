package com.gamut.feature.search

import com.gamut.core.database.FollowDao
import com.gamut.core.database.RecentDao
import com.gamut.core.model.PlayCount
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

data class TasteArtist(
    val key: String,
    val name: String,
    val score: Double,
    val followed: Boolean,
)

@Singleton
class TasteRepository
    @Inject
    constructor(
        private val follows: FollowDao,
        private val recents: RecentDao,
    ) {
        @Volatile private var cache: List<TasteArtist>? = null

        fun clear() {
            cache = null
        }

        suspend fun artists(): List<TasteArtist> {
            cache?.let { return it }
            val built =
                try {
                    build()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    return emptyList()
                }
            cache = built
            return built
        }

        private suspend fun build(now: Long = System.currentTimeMillis()): List<TasteArtist> {
            val follow = HashMap<String, Double>()
            val played = HashMap<String, Double>()
            val names = HashMap<String, String>()

            val followList = follows.all().sortedByDescending { it.followedAtEpochMs }
            followList.forEachIndexed { index, f ->
                val key = artistKey(f.name)
                if (key.isBlank()) return@forEachIndexed
                val recency = 1.0 - index.toDouble() / followList.size.coerceAtLeast(1)
                follow.merge(key, FOLLOW_WEIGHT + recency, Double::plus)
                names.putIfAbsent(key, f.name)
            }

            recents.plays(PLAY_SCAN).forEach { play ->
                val name = leadName(play.track.artist)
                val key = artistKey(name)
                if (key.isBlank() || name.equals("Various Artists", ignoreCase = true) || PlayCount.matches(name)) return@forEach
                played.merge(key, decay(now - play.playedAtEpochMs), Double::plus)
                names.putIfAbsent(key, name)
            }

            return (follow.keys + played.keys)
                .map { key -> key to (follow[key] ?: 0.0) + playScore(played[key] ?: 0.0, followed = key in follow) }
                .sortedByDescending { it.second }
                .take(MAX_ARTISTS)
                .map { (key, score) -> TasteArtist(key, names.getValue(key), score, key in follow) }
        }

        companion object {
            private const val FOLLOW_WEIGHT = 3.0
            private const val PLAY_SCAN = 200
            private const val MAX_ARTISTS = 24
            private const val PLAY_HALF_LIFE_DAYS = 21.0
            private const val PLAY_GAIN = 1.6
            private const val MS_PER_DAY = 86_400_000.0

            private const val PLAY_CAP = FOLLOW_WEIGHT - 0.1

            internal fun decay(ageMs: Long): Double = 0.5.pow(ageMs.coerceAtLeast(0L) / MS_PER_DAY / PLAY_HALF_LIFE_DAYS)

            internal fun playScore(
                weight: Double,
                followed: Boolean,
            ): Double {
                val raw = PLAY_GAIN * ln(1.0 + weight)
                return if (followed) raw else min(raw, PLAY_CAP)
            }

            private val LEAD_SPLIT = Regex("(?i)\\s+(featuring|feat\\.?|ft\\.?|with|x|&|and)\\s+|,|/")

            internal fun leadName(artist: String): String = artist.split(LEAD_SPLIT).first().trim()

            fun <T> weightedSample(
                ranked: List<T>,
                count: Int,
                random: Random,
            ): List<T> {
                val pool = ranked.withIndex().toMutableList()
                val picked = ArrayList<T>()
                while (picked.size < count && pool.isNotEmpty()) {
                    val weights = pool.map { (ranked.size - it.index).toDouble() }
                    var roll = random.nextDouble() * weights.sum()
                    var chosen = 0
                    for (i in weights.indices) {
                        roll -= weights[i]
                        if (roll <= 0) {
                            chosen = i
                            break
                        }
                    }
                    picked += pool.removeAt(chosen).value
                }
                return picked
            }
        }
    }
