package com.gamut.feature.search

import com.gamut.core.common.TrackIdentity
import com.gamut.core.network.YoutubeMusicSearchSource
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchSuggestionsRepository
    @Inject
    constructor(
        private val youtube: YoutubeMusicSearchSource,
    ) {
        private class Cached(
            val values: List<String>,
            val atMs: Long,
        )

        private val cache = ConcurrentHashMap<String, Cached>()

        @Volatile private var lastGood: List<String> = emptyList()

        fun localFor(input: String): List<String> {
            val key = TrackIdentity.fold(input)
            if (key.length < MIN_LENGTH) return emptyList()
            return lastGood.filter { TrackIdentity.fold(it).startsWith(key) }
        }

        suspend fun suggest(input: String): List<String> {
            val key = TrackIdentity.fold(input)
            if (key.length < MIN_LENGTH) return emptyList()
            cache[key]?.takeIf { System.currentTimeMillis() - it.atMs < TTL_MS }?.let {
                if (it.values.isNotEmpty()) lastGood = it.values
                return it.values
            }

            val fetched = withTimeoutOrNull(TIMEOUT_MS) { runCatching { youtube.suggestions(input.trim()) }.getOrNull() }
            val values = fetched ?: return localFor(input)
            if (cache.size >= MAX_ENTRIES) cache.clear()
            cache[key] = Cached(values, System.currentTimeMillis())
            if (values.isNotEmpty()) lastGood = values
            return values
        }

        private companion object {
            const val MIN_LENGTH = 2
            const val TIMEOUT_MS = 1_500L
            const val TTL_MS = 5 * 60 * 1_000L
            const val MAX_ENTRIES = 80
        }
    }

internal object SearchSuggestions {
    const val LIMIT = 8
    private const val RECENT_LIMIT = 3

    fun merge(
        typed: String,
        recents: List<String>,
        remote: List<String>,
    ): List<String> {
        val typedKey = TrackIdentity.fold(typed)
        if (typedKey.length < 2) return emptyList()
        val seen = hashSetOf(typedKey)
        val out = ArrayList<String>()
        recents
            .filter { TrackIdentity.fold(it).startsWith(typedKey) }
            .take(RECENT_LIMIT)
            .forEach { if (seen.add(TrackIdentity.fold(it))) out += it }
        remote.forEach { if (out.size < LIMIT && seen.add(TrackIdentity.fold(it))) out += it }
        return out
    }
}
