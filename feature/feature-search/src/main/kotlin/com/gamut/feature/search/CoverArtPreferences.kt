package com.gamut.feature.search

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CoverArtPreferences
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val prefs = context.getSharedPreferences("gamut_cover_art", Context.MODE_PRIVATE)
        private val _preferSingleCovers = MutableStateFlow(prefs.getBoolean(KEY_PREFER_SINGLE, DEFAULT_PREFER_SINGLE))

        val preferSingleCovers: StateFlow<Boolean> = _preferSingleCovers

        fun setPreferSingleCovers(value: Boolean) {
            _preferSingleCovers.value = value
            prefs.edit().putBoolean(KEY_PREFER_SINGLE, value).apply()
        }

        companion object {
            private const val KEY_PREFER_SINGLE = "prefer_single_covers"
            const val DEFAULT_PREFER_SINGLE = true
        }
    }
