package com.gamut.feature.playerui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object TranslationDisplay {
    private const val PREFS = "lyrics_translation"
    private const val KEY_HIDE_ORIGINAL = "hide_original"

    var hideOriginal by mutableStateOf(false)
        private set

    fun load(context: Context) {
        hideOriginal = prefs(context).getBoolean(KEY_HIDE_ORIGINAL, false)
    }

    fun setHideOriginal(
        context: Context,
        hide: Boolean,
    ) {
        hideOriginal = hide
        prefs(context).edit().putBoolean(KEY_HIDE_ORIGINAL, hide).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

internal fun LyricsState.Loaded.withoutOriginals(): LyricsState.Loaded =
    LyricsState.Loaded(lines.map { it.copy(original = null, originalWords = emptyList()) }, isSynced)
