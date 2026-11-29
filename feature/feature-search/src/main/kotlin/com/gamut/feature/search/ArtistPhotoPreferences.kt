package com.gamut.feature.search

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ArtistPhotoPreferences
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val prefs = context.getSharedPreferences("gamut_artist_photo", Context.MODE_PRIVATE)
        private val _preferYoutubeMusic = MutableStateFlow(prefs.getBoolean(KEY_PREFER_YOUTUBE, DEFAULT_PREFER_YOUTUBE))

        val preferYoutubeMusic: StateFlow<Boolean> = _preferYoutubeMusic

        fun setPreferYoutubeMusic(value: Boolean) {
            _preferYoutubeMusic.value = value
            prefs.edit().putBoolean(KEY_PREFER_YOUTUBE, value).apply()
        }

        companion object {
            private const val KEY_PREFER_YOUTUBE = "prefer_youtube_music"
            const val DEFAULT_PREFER_YOUTUBE = false
        }
    }
