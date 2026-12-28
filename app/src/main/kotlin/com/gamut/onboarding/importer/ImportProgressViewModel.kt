package com.gamut.onboarding.importer

import com.gamut.onboarding.ytmusic.YtSession
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gamut.feature.library.ImportProgressUi
import com.gamut.feature.library.ImportSourceUi
import com.gamut.feature.library.ImportSummaryUi
import com.gamut.feature.library.MissingSongUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class ImportProgressViewModel
    @Inject
    constructor(
        private val importer: LibraryImporter,
    ) : ViewModel() {
        val progress: StateFlow<ImportProgressUi?> =
            importer.state
                .map(::toUi)
                .stateIn(viewModelScope, SharingStarted.Eagerly, toUi(importer.state.value))

        fun cancel() = importer.cancel()

        fun importSpotifyLinks(text: String) = importer.startFromSpotifyLinks(text)

        fun importSpotifyFiles(uris: List<Uri>) = importer.startFromFiles(uris)

        fun importYouTubeLinks(text: String) = importer.startFromYouTubeLinks(text)

        fun importYouTubeAccount(session: YtSession) = importer.startFromYouTubeMusic(session)

        fun importAppleMusicLinks(text: String) = importer.startFromAppleMusicLinks(text)

        fun importDeezerLinks(text: String) = importer.startFromDeezerLinks(text)

        fun dismiss() = importer.acknowledge()

        private fun toUi(state: ImportState): ImportProgressUi? =
            when (state) {
                ImportState.Idle -> {
                    null
                }

                is ImportState.Reading -> {
                    ImportProgressUi.Running(
                        title = "Reading ${state.what}\u2026",
                        done = 0,
                        total = 0,
                        current = null,
                        source = state.source.toUi(),
                    )
                }

                is ImportState.Matching -> {
                    ImportProgressUi.Running(
                        title = state.playlist?.let { "Importing \u201C$it\u201D" } ?: "Importing your liked songs",
                        done = state.done,
                        total = state.total,
                        current = state.current,
                        source = state.source.toUi(),
                    )
                }

                is ImportState.Done -> {
                    ImportProgressUi.Finished(
                        title =
                            when {
                                state.songs == 0 -> {
                                    "Nothing could be imported"
                                }

                                state.cancelled -> {
                                    "Import stopped after ${state.songs} songs"
                                }

                                else -> {
                                    "Imported ${state.songs} songs" +
                                        if (state.playlists > 0) " into ${state.playlists} playlists" else ""
                                }
                            },
                        detail =
                            buildList {
                                val unchecked = state.missedTracks.count { it.reason == MissReason.CouldntCheck }
                                val notFound = state.missed - unchecked
                                if (notFound > 0) add("$notFound songs weren\u2019t found.")
                                if (unchecked > 0) add("$unchecked couldn\u2019t be checked. Try again.")
                                if (state.repeated > 0) add("${state.repeated} repeats skipped.")
                                if (state.unavailable > 0) add("${state.unavailable} unavailable at the source.")
                                if (state.unreadable > 0) add("${state.unreadable} links couldn\u2019t be read.")
                            }.joinToString(" ").ifEmpty { null },
                        isError = state.songs == 0,
                        source = state.source.toUi(),
                        missing = state.missedTracks.map { MissingSongUi(it.title, it.artist, it.playlist, it.reason == MissReason.CouldntCheck) },
                    )
                }

                is ImportState.Failed -> {
                    ImportProgressUi.Finished(title = state.message, detail = null, isError = true, source = state.source.toUi())
                }
            }
    }

internal fun ImportSource?.toUi(): ImportSourceUi? =
    when (this) {
        ImportSource.Spotify -> ImportSourceUi.Spotify
        ImportSource.YouTubeMusic -> ImportSourceUi.YouTubeMusic
        ImportSource.AppleMusic -> ImportSourceUi.AppleMusic
        ImportSource.Deezer -> ImportSourceUi.Deezer
        null -> null
    }

@HiltViewModel
class ImportReportViewModel
    @Inject
    constructor(
        private val store: ImportReportStore,
    ) : ViewModel() {
        fun summary(playlistId: Long): ImportSummaryUi? =
            store.pending(playlistId)?.let { report ->
                ImportSummaryUi(
                    source = report.source.toUi(),
                    requested = report.requested,
                    added = report.added,
                    missing = report.missed.map { MissingSongUi(it.title, it.artist, unchecked = it.reason == MissReason.CouldntCheck) },
                    repeated = report.repeated,
                    unavailable = report.unavailable,
                )
            }

        fun markSeen(playlistId: Long) = store.clear(playlistId)
    }
