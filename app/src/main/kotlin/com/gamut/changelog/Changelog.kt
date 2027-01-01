package com.gamut.changelog

import androidx.annotation.DrawableRes
import com.gamut.R

data class ChangeItem(
    val title: String,
    val detail: String? = null,
    @DrawableRes val shots: List<Int> = emptyList(),
)

data class ChangeSection(
    val title: String,
    val items: List<ChangeItem>,
)

data class ChangelogRelease(
    val id: String,
    val title: String,
    val subtitle: String,
    val sections: List<ChangeSection>,
)

internal data class ChangelogDecision(
    val toShow: List<ChangelogRelease>,
    val recordSilently: String?,
)

internal object ChangelogPolicy {
    fun decide(
        releases: List<ChangelogRelease>,
        seenId: String?,
        existingInstall: Boolean,
    ): ChangelogDecision {
        val newest = releases.firstOrNull() ?: return ChangelogDecision(emptyList(), null)
        if (seenId == null) {
            return if (existingInstall) {
                ChangelogDecision(releases, null)
            } else {
                ChangelogDecision(emptyList(), newest.id)
            }
        }
        val index = releases.indexOfFirst { it.id == seenId }
        return when {
            index == 0 -> ChangelogDecision(emptyList(), null)
            index > 0 -> ChangelogDecision(releases.take(index), null)
            else -> ChangelogDecision(listOf(newest), null)
        }
    }
}

object Changelog {
    val releases: List<ChangelogRelease> = listOf(Release220, Release202612)
}

private val Release220 =
    ChangelogRelease(
        id = "2.2.0",
        title = "What\u2019s new in Gamut 2.2.0",
        subtitle = "Comments and lyric cards come to the player.",
        sections =
            listOf(
                ChangeSection(
                    "Player",
                    listOf(ChangeItem("YouTube comments", "Read comments and replies from the player or its options menu.")),
                ),
                ChangeSection(
                    "Lyrics",
                    listOf(ChangeItem("Share lyrics", "Hold a line, pick up to five and share them as a card.")),
                ),
                ChangeSection(
                    "Sharing",
                    listOf(ChangeItem("Gamut links", "Shared songs now open in Gamut.")),
                ),
                ChangeSection(
                    "Player",
                    listOf(ChangeItem("Up next for you", "A short list of fresh picks under the player.")),
                ),
            ),
    )

private val Release202612 =
    ChangelogRelease(
        id = "2026-12-big-update",
        title = "What\u2019s new in Gamut",
        subtitle = "Everything that has changed in Gamut since your last update.",
        sections =
            listOf(
                ChangeSection(
                    "Bring your music with you",
                    listOf(
                        ChangeItem(
                            "Import from Spotify, YouTube Music, Apple Music and Deezer",
                            "Playlists and liked songs are matched song by song in Gamut\u2019s own catalog. Sign in, paste " +
                                "playlist links or choose a data file, then check the report of anything that could not be matched.",
                        ),
                        ChangeItem(
                            "A new first-run setup",
                            "Pick your name, theme and accent, and choose a folder on your phone or SD card for downloads.",
                        ),
                    ),
                ),
                ChangeSection(
                    "Player",
                    listOf(
                        ChangeItem(
                            "Four player styles",
                            "Classic, Mesh, Cover and Immersive. Switch any time in Settings, then Appearance.",
                            shots =
                                listOf(
                                    R.drawable.changelog_player_1,
                                    R.drawable.changelog_player_2,
                                    R.drawable.changelog_player_3,
                                ),
                        ),
                        ChangeItem(
                            "Animated covers",
                            "Releases that have a looping video cover play it in the player. Wi-Fi only is one switch away.",
                            shots = listOf(R.drawable.changelog_motion_cover),
                        ),
                        ChangeItem(
                            "Music videos, your way",
                            "A Video / Audio toggle in the player, and videos can sit in a box or fill the screen.",
                            shots = listOf(R.drawable.changelog_video_1, R.drawable.changelog_video_2),
                        ),
                        ChangeItem(
                            "Smarter lyrics",
                            "Lyrics are found across several sources and flow along word by word.",
                        ),
                        ChangeItem(
                            "Player gestures",
                            "Swipe on the cover for volume and double-tap either side to jump 5 seconds, with a short tutorial " +
                                "the first time.",
                        ),
                        ChangeItem("Waveform progress bar"),
                        ChangeItem("Cast to nearby devices"),
                        ChangeItem("Reorder the queue by dragging"),
                        ChangeItem(
                            "Stats for nerds",
                            "See the whole signal path, from the source to your output.",
                        ),
                    ),
                ),
                ChangeSection(
                    "Sound",
                    listOf(
                        ChangeItem(
                            "Bit-perfect output and direct USB DAC",
                            "Send each track to your DAC unchanged, at its own sample rate and bit depth. While it is on, the " +
                                "equalizer, spatial audio, speed and crossfade step aside.",
                        ),
                        ChangeItem(
                            "A deeper equalizer",
                            "64-bit parametric filters with frequency and Q for every band, plus headroom and dither.",
                        ),
                        ChangeItem(
                            "Spatial audio and headphone crossfeed",
                            "Simulated surround for headphones. It is not Dolby Atmos.",
                        ),
                        ChangeItem(
                            "Gapless playback, crossfade and silence trimming",
                            "The next track is preloaded so skips are instant. Preloading can be limited to Wi-Fi.",
                        ),
                        ChangeItem(
                            "Sound check",
                            "Play a sample clip right from the audio settings while you tune things.",
                        ),
                        ChangeItem(
                            "Optional lossless sources",
                            "Add your own addon server or module index and Gamut will prefer lossless or Atmos streams from it. " +
                                "Gamut ships no sources; you are responsible for what you add.",
                        ),
                    ),
                ),
                ChangeSection(
                    "Search and Discover",
                    listOf(
                        ChangeItem(
                            "A sectioned search",
                            "A top result, then tabs for Songs, Artists, Albums, Playlists and Lyrics, with paging.",
                        ),
                        ChangeItem(
                            "Search operators and moods",
                            "Try artist:, album:, lyrics: or playlist:, or just type a mood or genre.",
                        ),
                        ChangeItem("Better suggestions as you type"),
                        ChangeItem(
                            "A redesigned Discover",
                            "Recommendations now learn from what you listen to.",
                        ),
                        ChangeItem(
                            "Identify a song from Quick Settings",
                            "A new tile, plus a history of everything you have identified.",
                        ),
                    ),
                ),
                ChangeSection(
                    "Library and downloads",
                    listOf(
                        ChangeItem(
                            "Reworked album, artist, playlist and favorites pages",
                            "Pick a look for each in Appearance. Favorites even has a wheel.",
                            shots =
                                listOf(
                                    R.drawable.changelog_newui_1,
                                    R.drawable.changelog_newui_2,
                                    R.drawable.changelog_newui_3,
                                    R.drawable.changelog_newui_4,
                                ),
                        ),
                        ChangeItem(
                            "Album groups",
                            "Albums fold together in your lists, and you can download a whole album at once.",
                        ),
                        ChangeItem(
                            "Whole albums into playlists and favorites",
                            "Plus a search field on the album page.",
                        ),
                        ChangeItem(
                            "A new Storage & Downloads screen",
                            "Choose where downloads go, set the quality, limit them to Wi-Fi and manage the queue.",
                        ),
                        ChangeItem(
                            "Cover art, artist info and lyrics saved in your files",
                            "Other apps can read them too. Older downloads can be upgraded in one tap.",
                        ),
                        ChangeItem("Explicit tags on songs"),
                    ),
                ),
                ChangeSection(
                    "Everywhere else",
                    listOf(
                        ChangeItem(
                            "Pick up where you left off",
                            "Your queue and position are remembered between sessions.",
                        ),
                        ChangeItem(
                            "Android Auto, TV and tablets",
                            "Android Auto now supports voice requests and paging, and large screens get layouts of their own.",
                        ),
                        ChangeItem(
                            "Open audio files from other apps",
                            "Open or share an audio file straight into Gamut.",
                        ),
                        ChangeItem(
                            "A sturdier connection",
                            "Failed loads retry on their own and you are told when the internet is back.",
                        ),
                        ChangeItem(
                            "Redesigned settings",
                            "Appearance and Playback & Audio sit on live backgrounds, with Flow, Mercury, Blobs and Dither to choose from.",
                            shots = listOf(R.drawable.changelog_settings_1, R.drawable.changelog_settings_2),
                        ),
                        ChangeItem(
                            "A fresh look",
                            "New icons, new sheets and more responsive touch feedback throughout.",
                        ),
                    ),
                ),
            ),
    )
