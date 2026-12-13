package com.gamut.feature.library

import android.content.Context
import android.provider.MediaStore
import com.gamut.core.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalTrackMatcher
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val store: LocalMetadataStore,
    ) {
        suspend fun prefer(track: Track): Track =
            if (track.isLocal) {
                track
            } else {
                withContext(Dispatchers.IO) {
                    store.snapshot().values.firstOrNull { it.isLocal && sameSong(it, track) && exists(it) } ?: track
                }
            }

        private fun exists(track: Track): Boolean {
            val uri = track.localUri() ?: return false
            return runCatching {
                context.contentResolver
                    .query(uri, arrayOf(MediaStore.Audio.Media._ID), null, null, null)
                    ?.use { it.moveToFirst() } == true
            }.getOrDefault(false)
        }
    }
