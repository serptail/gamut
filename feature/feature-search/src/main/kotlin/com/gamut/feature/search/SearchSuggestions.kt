package com.gamut.feature.search

import com.gamut.core.common.TrackIdentity
import com.gamut.core.network.YoutubeMusicSearchSource
import com.gamut.core.network.YoutubeMusicSuggestions
import com.gamut.core.network.YtmSuggestions
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchSuggestionsRepository
    @Inject
    constructor(
        private val ytm: YoutubeMusicSuggestions,
        private val youtube: YoutubeMusicSearchSource,
    ) {
        private class Cached(
            val value: YtmSuggestions,
            val atMs: Long,
        )

        private val cache = ConcurrentHashMap<String, Cached>()

        @Volatile private var lastGood: List<String> = emptyList()

        fun localFor(input: String): List<String> {
            val key = TrackIdentity.fold(input)
            if (key.length < MIN_LENGTH) return emptyList()
            return lastGood.filter { TrackIdentity.fold(it).startsWith(key) }
        }

        /** Completions only. */
        suspend fun suggest(input: String): List<String> = fetch(input)?.completions ?: localFor(input)

        /**
         * One request to YouTube Music's own search box for both completions and artist/song/album cards.
         * Falls back to NewPipe's completion list (cards empty) if that call fails. Null only when both fail.
         */
        suspend fun fetch(input: String): YtmSuggestions? {
            val key = TrackIdentity.fold(input)
            if (key.length < MIN_LENGTH) return YtmSuggestions()
            cache[key]?.takeIf { System.currentTimeMillis() - it.atMs < TTL_MS }?.let { return it.value }

            val direct = withTimeoutOrNull(TIMEOUT_MS) { ytm.fetch(input.trim()) }?.clean()
            val value =
                direct?.takeIf { !it.isEmpty }
                    ?: withTimeoutOrNull(TIMEOUT_MS) { runCatching { youtube.suggestions(input.trim()) }.getOrNull() }
                        ?.map(::decodeHtmlEntities)
                        ?.filter { it.isNotBlank() }
                        ?.distinct()
                        ?.let { YtmSuggestions(completions = it) }
                    ?: direct
                    ?: return null
            if (cache.size >= MAX_ENTRIES) cache.clear()
            cache[key] = Cached(value, System.currentTimeMillis())
            if (value.completions.isNotEmpty()) lastGood = value.completions
            return value
        }

        private fun YtmSuggestions.clean() = copy(completions = completions.map(::decodeHtmlEntities).filter { it.isNotBlank() }.distinct())

        private companion object {
            const val MIN_LENGTH = 2
            const val TIMEOUT_MS = 1_500L
            const val TTL_MS = 5 * 60 * 1_000L
            const val MAX_ENTRIES = 80
        }
    }

private val NUMERIC_ENTITY = Regex("&#(?:[xX]([0-9a-fA-F]+)|([0-9]+));")

private val NAMED_ENTITIES =
    mapOf("&amp;" to "&", "&lt;" to "<", "&gt;" to ">", "&quot;" to "\"", "&apos;" to "'", "&nbsp;" to " ")

/**
 * Suggestion endpoints sometimes return HTML-escaped text (e.g. `&#1576;` for an Arabic letter).
 * Decodes numeric and the common named entities; runs twice to handle double-escaped input like `&amp;#1576;`.
 */
internal fun decodeHtmlEntities(raw: String): String {
    var text = raw
    repeat(2) {
        if (!text.contains('&')) return text
        text =
            NUMERIC_ENTITY.replace(text) { m ->
                val code = m.groupValues[1].takeIf { it.isNotEmpty() }?.toIntOrNull(16) ?: m.groupValues[2].toIntOrNull()
                if (code != null && Character.isValidCodePoint(code)) String(Character.toChars(code)) else m.value
            }
        NAMED_ENTITIES.forEach { (entity, char) -> text = text.replace(entity, char) }
    }
    return text
}
