package com.gamut.feature.search

import android.content.Context
import com.gamut.core.common.TrackIdentity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ln
import kotlin.math.pow

enum class HistoryKind { QUERY, ARTIST, SONG, ALBUM, VIDEO }

data class HistoryItem(
    val kind: HistoryKind,
    val title: String,
    val subtitle: String = "",
    val imageUrl: String? = null,
    val id: String = "",
    val typed: String = "",
    val count: Int = 1,
    val usedAtMs: Long = 0L,
) {
    val key: String
        get() =
            when (kind) {
                HistoryKind.QUERY -> SuggestionKeys.text(title)
                HistoryKind.ARTIST -> SuggestionKeys.artist(title)
                HistoryKind.SONG -> SuggestionKeys.song(title, subtitle)
                HistoryKind.ALBUM -> SuggestionKeys.album(title, subtitle)
                HistoryKind.VIDEO -> SuggestionKeys.video(id)
            }

    fun toSuggestion(): Suggestion =
        when (kind) {
            HistoryKind.QUERY -> Suggestion.Text(title, Suggestion.Origin.RECENT)
            HistoryKind.ARTIST -> Suggestion.Artist(title, imageUrl, id.toLongOrNull() ?: -1L, fans = 0L, followed = false)
            HistoryKind.SONG -> Suggestion.Song(title, subtitle, imageUrl, rank = 0L, explicit = false, videoId = id.ifBlank { null })
            HistoryKind.ALBUM -> Suggestion.Album(title, subtitle, imageUrl, id.toLongOrNull() ?: -1L)
            HistoryKind.VIDEO -> Suggestion.Video(id, title, subtitle, plays = null)
        }
}

internal object HistoryLog {
    const val KEPT = 60
    const val SHOWN = 12
    private const val HALF_LIFE_DAYS = 30.0
    private const val MS_PER_DAY = 86_400_000.0

    fun add(
        items: List<HistoryItem>,
        item: HistoryItem,
        now: Long,
    ): List<HistoryItem> {
        if (item.title.trim().length < 2 && item.kind == HistoryKind.QUERY) return items
        val before = items.firstOrNull { it.key == item.key }
        val merged =
            item.copy(
                imageUrl = item.imageUrl ?: before?.imageUrl,
                id = item.id.ifBlank { before?.id.orEmpty() },
                typed = listOfNotNull(item.typed, before?.typed).filter { it.isNotBlank() }.minByOrNull { it.length }.orEmpty(),
                count = (before?.count ?: 0) + 1,
                usedAtMs = now,
            )
        return (listOf(merged) + items.filterNot { it.key == item.key }).take(KEPT)
    }

    fun habit(
        item: HistoryItem,
        typed: String,
        now: Long,
    ): Double {
        val age = (now - item.usedAtMs).coerceAtLeast(0L) / MS_PER_DAY
        val fresh = 0.5.pow(age / HALF_LIFE_DAYS)
        val often = (0.55 + ln(item.count.coerceAtLeast(1).toDouble()) / 3.0).coerceAtMost(1.0)
        return fresh * often * if (ledFrom(item, typed)) 1.0 else 0.5
    }

    fun ledFrom(
        item: HistoryItem,
        typed: String,
    ): Boolean {
        val was = TrackIdentity.fold(item.typed)
        val isNow = TrackIdentity.fold(typed)
        return was.isNotEmpty() && isNow.isNotEmpty() && (was == isNow || (isNow.length >= 2 && was.startsWith(isNow)))
    }

    private const val FIELD = '\u001F'
    private const val RECORD = '\u001E'

    fun encode(items: List<HistoryItem>): String =
        items.joinToString(RECORD.toString()) { i ->
            listOf(i.kind.name, i.title, i.subtitle, i.imageUrl.orEmpty(), i.id, i.typed, i.count.toString(), i.usedAtMs.toString())
                .joinToString(FIELD.toString()) { it.replace(FIELD, ' ').replace(RECORD, ' ') }
        }

    fun decode(text: String): List<HistoryItem> =
        text.split(RECORD).mapNotNull { record ->
            val f = record.split(FIELD)
            val kind = HistoryKind.entries.firstOrNull { it.name == f[0] } ?: return@mapNotNull null
            if (f.size < 8 || f[1].isBlank()) return@mapNotNull null
            HistoryItem(kind, f[1], f[2], f[3].ifBlank { null }, f[4], f[5], f[6].toIntOrNull() ?: 1, f[7].toLongOrNull() ?: 0L)
        }
}

@Singleton
class SearchHistoryStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val prefs = context.getSharedPreferences("recent_searches", Context.MODE_PRIVATE)
        private val _items = MutableStateFlow(read())
        val items: StateFlow<List<HistoryItem>> = _items.asStateFlow()

        fun add(item: HistoryItem) = write(HistoryLog.add(_items.value, item, System.currentTimeMillis()))

        fun remove(item: HistoryItem) = write(_items.value.filterNot { it.key == item.key })

        fun clear() = write(emptyList())

        private fun write(items: List<HistoryItem>) {
            _items.value = items
            prefs.edit().putString(KEY, HistoryLog.encode(items)).remove(OLD_KEY).apply()
        }

        private fun read(): List<HistoryItem> {
            prefs.getString(KEY, null)?.let { return HistoryLog.decode(it) }
            val now = System.currentTimeMillis()
            return prefs
                .getString(OLD_KEY, "")
                .orEmpty()
                .split('\n')
                .filter { it.isNotBlank() }
                .mapIndexed { i, text -> HistoryItem(HistoryKind.QUERY, text, typed = text, usedAtMs = now - i) }
        }

        private companion object {
            const val KEY = "entries"
            const val OLD_KEY = "queries"
        }
    }
