<div align="center">

<a href="https://github.com/serptail/gamut/releases/tag/v2.0.0">
  <img src="https://img.shields.io/badge/%F0%9F%8E%89%20v2.0.0%20IS%20OUT%20NOW-Download%20%E2%9E%9C-6e4ed8?style=for-the-badge" alt="v2.0.0 is out now, download">
</a>

<br><br>

<a href="https://serptail.github.io/gamut/">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="gamut-brandkit/svg/gamut-horizontal-color-lighttext.svg">
    <img src="gamut-brandkit/svg/gamut-horizontal-color-darktext.svg" alt="gamut" width="600">
  </picture>
</a>

<br><br>

**Free, open source music streaming for Android.**<br>
Stream any song, build your library, take it offline.

<br>

[![Release](https://img.shields.io/github/v/release/serptail/gamut?style=flat-square&color=6e4ed8&label=Release)](https://github.com/serptail/gamut/releases/latest)
[![CI](https://img.shields.io/github/actions/workflow/status/serptail/gamut/ci.yml?branch=main&style=flat-square&label=CI)](https://github.com/serptail/gamut/actions/workflows/ci.yml)
![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
[![License](https://img.shields.io/badge/License-AGPL%20v3-blue?style=flat-square)](LICENSE)

[![Architecture diagram](https://gitdiagram.com/diagram-badge.svg)](https://gitdiagram.com/serptail/gamut?utm_source=readme&utm_medium=badge)

[**Download**](https://github.com/serptail/gamut/releases/latest) &nbsp;·&nbsp;
[Website](https://serptail.github.io/gamut/) &nbsp;·&nbsp;
[Features](#features) &nbsp;·&nbsp;
[Build from source](#building-from-source) &nbsp;·&nbsp;
[Report a bug](https://github.com/serptail/gamut/issues/new) &nbsp;·&nbsp;
[Support](#support)

<br>

<p>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/screens/discover-dark.webp">
    <img src="docs/screens/discover-light.webp" width="23%" alt="Discover">
  </picture>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/screens/library-dark.webp">
    <img src="docs/screens/library-light.webp" width="23%" alt="Library">
  </picture>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/screens/favorites-dark.webp">
    <img src="docs/screens/favorites-light.webp" width="23%" alt="Favorites">
  </picture>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/screens/shazam-dark.webp">
    <img src="docs/screens/shazam-light.webp" width="23%" alt="Song recognition">
  </picture>
</p>

</div>

## Table of Contents

- [Overview](#overview)
- [Features](#features)
- [Screenshots](#screenshots)
- [Installation](#installation)
- [How It Works](#how-it-works)
- [Architecture](#architecture)
- [Tech Stack](#tech-stack)
- [Project Structure](#project-structure)
- [Building from Source](#building-from-source)
- [Permissions and Privacy](#permissions-and-privacy)
- [Troubleshooting](#troubleshooting)
- [FAQ](#faq)
- [Contributing](#contributing)
- [Support](#support)
- [Acknowledgements](#acknowledgements)
- [Disclaimer](#disclaimer)
- [License](#license)

## Overview

gamut is a complete music app for Android: search and play songs, build playlists, follow artists, download for offline listening, and keep everything in sync across devices. It has no subscription, no ads and no paywalled features, and it works without an account.

It is built entirely with Kotlin and Jetpack Compose, split into a modular Gradle project, with an optional Supabase backend that handles sync.

**Typical workflow:**

1. Moving from another app? **Import** your playlists and liked songs from Spotify, YouTube Music, Apple Music or Deezer.
2. Open **Discover** and browse charts, or search for any artist, song, album or lyric.
3. Tap a result to start playback, pick a **player style**, and shape the sound with **Mods** and the **equalizer**.
4. Like songs, add them to **playlists** with mood tags, and follow artists.
5. Download songs or whole albums for **offline** playback.
6. Hear something out loud? Tap the **Shazam** button or the Quick Settings tile to identify it.

> **No account required.** Search, stream and build a library without signing up. Sign in with Google only if you want your favorites, playlists and followed artists to sync across devices.

## Features

| Area | What it does |
|---|---|
| **Discover** | Opens on albums on the rise, with Trending, Billboard, Latest and Albums charts, and recommendations that learn from what you play. Sectioned search with a top result and tabs for Songs, Artists, Albums, Playlists and Lyrics, plus operators like `artist:`, `album:`, `lyrics:` and `playlist:` |
| **Library** | Liked songs, playlists with mood tags, followed artists, offline downloads, plus the music already stored on your phone. Albums fold into groups, and whole albums can be added to playlists and favorites |
| **Player** | Four styles (Classic, Mesh, Cover and Immersive) with colors drawn from the artwork, animated looping covers, a Video / Audio toggle for music videos, lyrics from several sources that follow the song word by word, a waveform progress bar, swipe and double-tap gestures, drag-to-reorder queue, sleep timer, casting, and a Stats for nerds view of the signal path |
| **Mods** | Nightcore, Daycore, Slowed + Reverb and Lo-Fi presets, or dial speed, pitch and bass yourself. Pitch can follow speed (tape style) or stay in key |
| **Equalizer** | 10-band parametric EQ from 60 Hz to 14 kHz with 64-bit filters, presets, adjustable frequency and Q, automatic headroom and dither |
| **Sound** | Bit-perfect output and direct USB DAC, spatial audio and headphone crossfeed, gapless playback with crossfade and silence trimming, and a sound check clip in the audio settings. While bit-perfect is on, the equalizer, spatial audio, speed and crossfade step aside |
| **Song recognition** | Built-in Shazam button and a Quick Settings tile. Hold your phone near the music and gamut tells you what is playing, and keeps a history of everything you identified |
| **Import** | Bring playlists and liked songs from Spotify, YouTube Music, Apple Music and Deezer. Tracks are matched one by one, and a report lists anything that could not be found |
| **Offline** | Download songs or whole albums once and play them with no connection. Choose the folder or SD card, set the quality, limit downloads to Wi-Fi, and manage the queue. Cover art, artist info and lyrics are saved in the files |
| **Sync** | Optional Google sign-in syncs favorites, playlists and followed artists to a new phone |
| **Sharing** | Send a song as a card image with its link, or just the URL, in the color you like |
| **Everywhere** | Android Auto browsing with voice requests and paging, Android TV, tablet layouts, notification and lock-screen controls, opening audio files from other apps, and your queue and position remembered between sessions |
| **Appearance** | Light, dark, system or automatic themes, adaptive backgrounds (Flow, Mercury, Blobs and Dither), and a choice of look for album, artist, playlist and favorites pages |

## Screenshots

<table>
  <tr>
    <th align="center">Discover</th>
    <th align="center">Library</th>
    <th align="center">Favorites</th>
    <th align="center">Song recognition</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/screens/discover-dark.webp" width="190" alt="Discover, dark"></td>
    <td align="center"><img src="docs/screens/library-dark.webp" width="190" alt="Library, dark"></td>
    <td align="center"><img src="docs/screens/favorites-dark.webp" width="190" alt="Favorites, dark"></td>
    <td align="center"><img src="docs/screens/shazam-dark.webp" width="190" alt="Song recognition, dark"></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screens/discover-light.webp" width="190" alt="Discover, light"></td>
    <td align="center"><img src="docs/screens/library-light.webp" width="190" alt="Library, light"></td>
    <td align="center"><img src="docs/screens/favorites-light.webp" width="190" alt="Favorites, light"></td>
    <td align="center"><img src="docs/screens/shazam-light.webp" width="190" alt="Song recognition, light"></td>
  </tr>
</table>

<p align="center"><em>Every screen ships with matching dark and light themes. Library and Favorites pick up their background colors from the artwork that is playing.</em></p>

## Installation

gamut runs on **Android 8.0 (API 26) and newer**, on phones and tablets.

1. Open the [latest release](https://github.com/serptail/gamut/releases/latest) and download `.apk`.
2. Open the file on your phone. If Android asks, allow installs from your browser for this one time.
3. Launch gamut. No account or setup is needed.

> **Updates are built in.** gamut checks for new releases itself and downloads them in the background.

> **Note:** Official release builds target `arm64-v8a` and `armeabi-v7a`, which covers virtually all Android phones, 64-bit and 32-bit. Build from source if you need another ABI.

## How It Works

gamut does not host any music. When you play a track, it finds a matching source on YouTube Music and streams it, caching the result so repeat plays and the next song in the queue start quickly.

```mermaid
flowchart LR
    A([Track selected]) --> B["Search YouTube Music<br/>songs first, then broader"]
    B --> C{"Score candidates<br/>title, artist, duration"}
    C -->|best match above confidence floor| D["Resolve stream URL"]
    C -->|nothing good enough| X([Playback error shown])
    D --> E["NewPipe Extractor"]
    E -->|timeout or failure| F["yt-dlp fallback"]
    E --> G[("Cached stream URL")]
    F --> G
    G --> H["Media3 player<br/>Mod and EQ audio processors"]
```

- **Matching.** Candidates are ranked by how well their title and channel match the track, with a bonus for official catalog and "Topic" uploads and penalties for stray words and derivative uploads. The track's duration is used as a sanity check.
- **Resolving.** NewPipe Extractor is tried first. If it times out or fails, gamut falls back to an embedded yt-dlp, which updates itself in the background.
- **Prefetching.** Upcoming tracks are resolved ahead of time on suitable connections, and resolved URLs are cached until they expire.
- **Metadata.** Artwork, artists and album details are enriched from public catalogs through a small Supabase edge function (`resolve-metadata`), with an allow-list on artwork hosts.
- **Staying alive.** Streaming sources change often. A scheduled workflow tests new NewPipe Extractor and yt-dlp releases every six hours and proposes version bumps, and the app can prompt you to update when a fix ships.

## Architecture

gamut is a multi-module Gradle project. Feature modules depend on core modules, never on each other, and `:app` wires everything together with Hilt.

| Module | Responsibility |
|---|---|
| `:app` | Entry points, navigation, onboarding and library importers, profile and account screens, in-app updater and changelog, settings, Shazam listening service and Quick Settings tile |
| `:feature:feature-search` | Discover, search, artist and album screens, charts, song recognition |
| `:feature:feature-library` | Favorites, playlists and mood tags, downloads UI, on-device music |
| `:feature:feature-player-ui` | Player screen and styles, lyrics, queue, equalizer, Mod sheet, cast sheet, sleep timer, sharing |
| `:feature:feature-resolver` | Track-to-stream resolution, candidate scoring, prefetching, download manager, yt-dlp updater |
| `:core:core-cast` | Casting to nearby devices: cast controller, local media server for the stream |
| `:core:core-player` | Media3 player, media session service, Mod and sound-engine audio processors, equalizer, Android Auto browse tree |
| `:core:core-database` | Room database, DAOs, download index, recently played |
| `:core:core-network` | HTTP clients for search, catalogs and recognition |
| `:core:core-sync` | Supabase client, Google sign-in, sync of favorites, playlists and follows |
| `:core:core-model` / `core-common` | Shared models and utilities |
| `:core:core-designsystem` | Theme, typography, shared Compose components |
| `:baselineprofile` | Baseline and startup profile generation |
| `:tools:extractor-smoke` | Smoke test used to validate extractor upgrades |

## Tech Stack

**Android app**

| Concern | Choice |
|---|---|
| Language and UI | Kotlin 2.0, Jetpack Compose, Material 3 |
| Dependency injection | Hilt (with KSP) |
| Playback | AndroidX Media3, custom audio processors for Mods and EQ |
| Persistence | Room |
| Networking | Retrofit, OkHttp, Ktor, kotlinx.serialization |
| Streaming sources | NewPipe Extractor, youtubedl-android (yt-dlp) |
| Images and color | Coil, AndroidX Palette, Haze (blur) |
| Background work | WorkManager |
| Sync and auth | Supabase (Kotlin client), Credential Manager with Google ID |
| Performance | Baseline Profiles, Profile Installer |

**Backend** (optional, for sync): Supabase Postgres with row level security, and two Deno edge functions.

**Tooling:** Gradle Kotlin DSL with a version catalog, GitHub Actions for CI, releases, database backups and dependency bumps.

## Project Structure

```
.github/workflows/        ci, release, backup, keepalive, extractor-bump
app/                      Application module (entry points, update flow, accounts)
baselineprofile/          Baseline profile generator
core/
├── core-cast/            Casting to nearby devices
├── core-common/          Shared utilities
├── core-database/        Room entities, DAOs, download index
├── core-designsystem/    Theme and shared Compose UI
├── core-model/           Domain models
├── core-network/         API clients (search, catalogs, recognition)
├── core-player/          Media3 player, audio processors, equalizer, media session
└── core-sync/            Supabase client, auth, sync
feature/
├── feature-library/      Favorites, playlists, downloads, local music
├── feature-player-ui/    Player, lyrics, queue, EQ, Mods, sharing
├── feature-resolver/     Source resolution, scoring, downloads
└── feature-search/       Discover, search, artist and album pages
gamut-brandkit/           Logos and Android drawables
docs/                     Project website (GitHub Pages) and screenshots
scripts/                  bump_extractors.py
supabase/
├── functions/            resolve-metadata, delete-account
├── migrations/           SQL schema
└── tests/                Row level security tests
tools/extractor-smoke/    Extractor smoke test
```

```mermaid
%% Generated by https://gitdiagram.com/serptail/gamut
flowchart TD

subgraph group_app["App and experience"]
  node_appentry["App entry<br/>[MainActivity.kt]"]
end

subgraph group_discovery["Discovery and recognition"]
  node_discover["Discover feed"]
  node_search["Track search"]
  node_catalogs["Music catalogs<br/>[DeezerChartsApi.kt]"]
  node_recognition["Song recognition<br/>[ShazamSession.kt]"]
  node_shazamservice["Recognition service"]
  node_shazamclient["Shazam client<br/>[ShazamClient.kt]"]
end

subgraph group_playback["Playback and offline"]
  node_tracksource["Source resolution"]
  node_youtube["YouTube extractor"]
  node_playerui["Player interface<br/>[PlayerScreen.kt]"]
  node_musicplayer["Music player"]
  node_session["Media session"]
  node_audioprocessing["Audio effects"]
  node_downloads["Offline downloads"]
  node_downloadservice["Download service<br/>[DownloadService.kt]"]
  node_storage["Storage settings<br/>[StorageSettings.kt]"]
end

subgraph group_data["Library and sync"]
  node_library["Library and playlists"]
  node_localmusic["Local music"]
  node_database[("App database<br/>[GamutDatabase.kt]")]
  node_downloadindex["Download index<br/>[DownloadIndex.kt]"]
  node_sync["Cloud sync<br/>[SyncEngine.kt]"]
  node_auth["Account sign-in<br/>[AuthRepository.kt]"]
end

node_listener(("Listener"))
node_supabase[("Supabase")]

node_listener -->|"opens app"| node_appentry
node_appentry -->|"browses"| node_discover
node_appentry -->|"searches"| node_search
node_discover -->|"loads charts"| node_catalogs
node_search -->|"searches tracks"| node_youtube
node_listener -->|"identifies music"| node_recognition
node_recognition -->|"uses service"| node_shazamservice
node_shazamclient -.->|"supports sessions"| node_recognition
node_listener -->|"selects track"| node_playerui
node_playerui -.->|"resolves track"| node_tracksource
node_tracksource -.->|"resolves stream"| node_youtube
node_youtube -.->|"provides stream"| node_musicplayer
node_musicplayer -.->|"processes audio"| node_audioprocessing
node_session -->|"controls playback"| node_musicplayer
node_listener -->|"builds library"| node_library
node_library -.->|"stores library"| node_database
node_listener -->|"browses device music"| node_localmusic
node_listener -->|"downloads tracks"| node_downloads
node_downloads -->|"resolves download"| node_tracksource
node_downloads -->|"records downloads"| node_downloadindex
node_downloadservice -->|"observes batch"| node_downloads
node_downloadindex -->|"reads database"| node_database
node_listener -->|"signs in optionally"| node_auth
node_auth -.->|"authenticates sync"| node_sync
node_sync -->|"syncs library"| node_supabase
node_sync -->|"syncs local data"| node_database
node_listener -->|"sets download options"| node_storage

click node_appentry "https://github.com/serptail/gamut/blob/main/app/src/main/kotlin/com/gamut/MainActivity.kt"
click node_discover "https://github.com/serptail/gamut/blob/main/feature/feature-search/src/main/kotlin/com/gamut/feature/search/DiscoverRepository.kt"
click node_search "https://github.com/serptail/gamut/blob/main/feature/feature-search/src/main/kotlin/com/gamut/feature/search/SearchRepository.kt"
click node_catalogs "https://github.com/serptail/gamut/blob/main/core/core-network/src/main/kotlin/com/gamut/core/network/DeezerChartsApi.kt"
click node_recognition "https://github.com/serptail/gamut/blob/main/feature/feature-search/src/main/kotlin/com/gamut/feature/search/ShazamSession.kt"
click node_shazamservice "https://github.com/serptail/gamut/blob/main/app/src/main/kotlin/com/gamut/ShazamListenService.kt"
click node_shazamclient "https://github.com/serptail/gamut/blob/main/core/core-network/src/main/kotlin/com/gamut/core/network/ShazamClient.kt"
click node_tracksource "https://github.com/serptail/gamut/blob/main/feature/feature-resolver/src/main/kotlin/com/gamut/feature/resolver/ResolveTrackSourceUseCase.kt"
click node_youtube "https://github.com/serptail/gamut/blob/main/feature/feature-resolver/src/main/kotlin/com/gamut/feature/resolver/NewPipeYoutubeSource.kt"
click node_playerui "https://github.com/serptail/gamut/blob/main/feature/feature-player-ui/src/main/kotlin/com/gamut/feature/playerui/PlayerScreen.kt"
click node_musicplayer "https://github.com/serptail/gamut/blob/main/core/core-player/src/main/kotlin/com/gamut/core/player/Media3MusicPlayer.kt"
click node_session "https://github.com/serptail/gamut/blob/main/core/core-player/src/main/kotlin/com/gamut/core/player/GamutMediaSessionService.kt"
click node_audioprocessing "https://github.com/serptail/gamut/blob/main/core/core-player/src/main/kotlin/com/gamut/core/player/SoundEngineProcessor.kt"
click node_downloads "https://github.com/serptail/gamut/blob/main/feature/feature-resolver/src/main/kotlin/com/gamut/feature/resolver/TrackDownloadManager.kt"
click node_downloadservice "https://github.com/serptail/gamut/blob/main/feature/feature-resolver/src/main/kotlin/com/gamut/feature/resolver/DownloadService.kt"
click node_library "https://github.com/serptail/gamut/blob/main/feature/feature-library/src/main/kotlin/com/gamut/feature/library/LibraryRepository.kt"
click node_localmusic "https://github.com/serptail/gamut/blob/main/feature/feature-library/src/main/kotlin/com/gamut/feature/library/LocalMusicScreen.kt"
click node_database "https://github.com/serptail/gamut/blob/main/core/core-database/src/main/kotlin/com/gamut/core/database/GamutDatabase.kt"
click node_downloadindex "https://github.com/serptail/gamut/blob/main/core/core-database/src/main/kotlin/com/gamut/core/database/DownloadIndex.kt"
click node_sync "https://github.com/serptail/gamut/blob/main/core/core-sync/src/main/kotlin/com/gamut/core/sync/SyncEngine.kt"
click node_auth "https://github.com/serptail/gamut/blob/main/core/core-sync/src/main/kotlin/com/gamut/core/sync/AuthRepository.kt"
click node_storage "https://github.com/serptail/gamut/blob/main/feature/feature-resolver/src/main/kotlin/com/gamut/feature/resolver/StorageSettings.kt"

classDef toneNeutral fill:#f8fafc,stroke:#334155,stroke-width:1.5px,color:#0f172a
classDef toneBlue fill:#dbeafe,stroke:#2563eb,stroke-width:1.5px,color:#172554
classDef toneAmber fill:#fef3c7,stroke:#d97706,stroke-width:1.5px,color:#78350f
classDef toneMint fill:#dcfce7,stroke:#16a34a,stroke-width:1.5px,color:#14532d
classDef toneRose fill:#ffe4e6,stroke:#e11d48,stroke-width:1.5px,color:#881337
classDef toneIndigo fill:#e0e7ff,stroke:#4f46e5,stroke-width:1.5px,color:#312e81
classDef toneTeal fill:#ccfbf1,stroke:#0f766e,stroke-width:1.5px,color:#134e4a
class node_appentry toneBlue
class node_discover,node_search,node_catalogs,node_recognition,node_shazamservice,node_shazamclient,node_supabase toneAmber
class node_tracksource,node_youtube,node_playerui,node_musicplayer,node_session,node_audioprocessing,node_downloads,node_downloadservice,node_storage toneMint
class node_library,node_localmusic,node_database,node_downloadindex,node_sync,node_auth toneRose
class node_listener toneIndigo
```

## Building from Source

### Prerequisites

- JDK 21
- Android SDK with platform 35
- Android Studio (current stable) or the command line

### Build

```bash
git clone https://github.com/serptail/gamut.git
cd gamut
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`.

Run the unit tests:

```bash
./gradlew testDebugUnitTest
```

### Optional: enable sync

Sync is **off by default** in a fresh checkout. Everything else works without it. To enable Google sign-in and sync, create a `local.properties` file in the project root:

```properties
SUPABASE_URL=https://your-project.supabase.co
SUPABASE_ANON_KEY=your-anon-key
GOOGLE_WEB_CLIENT_ID=your-google-web-client-id.apps.googleusercontent.com
```

When `SUPABASE_URL` or `SUPABASE_ANON_KEY` is blank, the sync layer disables itself. `local.properties` is git-ignored.

## Permissions and Privacy

| Permission | Why it is needed |
|---|---|
| `INTERNET` | Search, streaming, lyrics and catalog data |
| `RECORD_AUDIO` | Only while you run song recognition |
| `READ_MEDIA_AUDIO` | Playing music files already on your phone |
| `MODIFY_AUDIO_SETTINGS` | Routing audio to external outputs such as a USB DAC |
| Foreground services (media playback, data sync, microphone) | Background playback, downloads and recognition |

With sync, gamut stores only your favorite songs, playlists and the artists you follow, and nothing else. Read the full [privacy policy](https://serptail.github.io/gamut/privacy-policy/).

## Troubleshooting

| Symptom | Fix |
|---|---|
| "Songs can't be loaded right now" | The music source has probably changed. Check for an update inside the app or on the [releases page](https://github.com/serptail/gamut/releases/latest), and try again later |
| A track starts slowly or fails once | Retry. Stream URLs expire, and gamut refreshes and re-resolves them automatically |
| Android blocks the install | Allow installs from your browser (or file manager) for this one time in system settings |
| Song recognition does nothing | Grant the microphone permission and hold the phone closer to the audio source |
| Some songs were missed during import | Open the import report to see what could not be matched, then search for those songs and add them by hand |
| Local files do not appear | Grant the audio permission, then open **Library → On this device** |
| No Google sign-in in a self-built app | Sync needs the `local.properties` keys described in [Optional: enable sync](#optional-enable-sync) |

Still stuck? [Open an issue](https://github.com/serptail/gamut/issues/new) with what happened and which phone you use.

## FAQ

<details>
<summary><strong>Is gamut really free?</strong></summary>

Yes. Streaming, downloads and every feature are free. gamut is open source under the GNU AGPLv3, so you can read the code, change it and share it, as long as your changes stay open under the same license.
</details>

<details>
<summary><strong>Do I need an account?</strong></summary>

No. Sign in with Google only if you want your favorites, playlists and followed artists to sync across devices.
</details>

<details>
<summary><strong>Can I bring my playlists from Spotify or another app?</strong></summary>

Yes. Import playlists and liked songs from Spotify, YouTube Music, Apple Music or Deezer. gamut matches them song by song in its own catalog and shows a report of anything it could not find.
</details>

<details>
<summary><strong>Where does the music come from?</strong></summary>

gamut searches and streams from YouTube Music, and also plays the files already on your phone, so everything lives in one library.
</details>

<details>
<summary><strong>Does it work offline?</strong></summary>

Yes. Songs you download in gamut play with no connection, and the files on your phone always play.
</details>

<details>
<summary><strong>What is bit-perfect output?</strong></summary>

With a USB DAC connected, gamut can send each track to it unchanged, at its own sample rate and bit depth. While it is on, the equalizer, spatial audio, speed and crossfade step aside. The result is only as good as the source, and streams from YouTube Music are not lossless.
</details>

<details>
<summary><strong>Is there an iPhone or desktop version?</strong></summary>

No. gamut is Android only, with support for phones, tablets, Android TV and Android Auto.
</details>

## Contributing

Bug reports, ideas and pull requests are all welcome.

1. [Open an issue](https://github.com/serptail/gamut/issues/new) first for anything non-trivial, so the approach can be agreed on.
2. Fork the repository and create a branch.
3. Follow the official Kotlin code style (`kotlin.code.style=official`) and the existing module boundaries.
4. Make sure the same checks CI runs pass locally:

   ```bash
   ./gradlew :app:assembleDebug testDebugUnitTest
   supabase test db   # if you touched supabase/
   ```

5. Open a pull request describing what changed and why.

When reporting a bug, include your Android version, device model and the steps that trigger it.

## Support

gamut is free and built in the open. If you enjoy it, any of these helps keep it that way:

- [Star the repository](https://github.com/serptail/gamut) so others can find it
- [Donate on Ko-fi](https://ko-fi.com/serptail)
- [Sponsor on GitHub](https://github.com/sponsors/serptail)
- Tell a friend

## Acknowledgements

gamut stands on the shoulders of excellent open source projects and public services:

- [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) and [yt-dlp](https://github.com/yt-dlp/yt-dlp) (via [youtubedl-android](https://github.com/yausername/youtubedl-android)) for stream resolution
- [AndroidX Media3](https://developer.android.com/media/media3), [Jetpack Compose](https://developer.android.com/compose), [Room](https://developer.android.com/training/data-storage/room) and [Hilt](https://dagger.dev/hilt/)
- [Coil](https://coil-kt.github.io/coil/) and [Haze](https://github.com/chrisbanes/haze)
- [Phosphor Icons](https://phosphoricons.com) by Helena Zhang and Tobias Fried for the player and interface icons, through the [PhosphorIcon-compose](https://github.com/dev778g-me/PhosphorIcon-compose) Compose library by [@dev778g-me](https://github.com/dev778g-me)
- [Paper Shaders for Android](https://github.com/AndreFrelicot/paper-shaders-android) by [@AndreFrelicot](https://github.com/AndreFrelicot), a Jetpack Compose and AGSL port of the Paper Shaders effects by Paper Design, for the animated Mercury, Metaballs and Dithering backgrounds
- [Amplituda](https://github.com/lincollincol/Amplituda) by [@lincollincol](https://github.com/lincollincol) for audio waveform extraction
- [BitChord](https://github.com/kushagrasinghx/BitChord) by [@kushagrasinghx](https://github.com/kushagrasinghx) (GPLv3), from which the bit-perfect and USB DAC audio output, the external source addon system and JioSaavn source were adapted
- [Mornye](https://github.com/mornyeapp/Mornye) by zarzet (LGPLv3), the reference for parts of the bit-perfect PCM, USB audio descriptor and volume logic and their tests
- [Sekai Tune](https://github.com/rgsekai/sekai-tune) by [@rgsekai](https://github.com/rgsekai) (GPLv3), the source of the immersive player style
- [InnerTubeX](https://github.com/MetrolistGroup/innertubex) by the Metrolist Group (GPLv3) for YouTube stream extraction
- [Supabase](https://supabase.com) for the optional sync backend
- [LRCLIB](https://lrclib.net) for synced lyrics
- [billboard-hot-100](https://github.com/mhollingshead/billboard-hot-100) by [@mhollingshead](https://github.com/mhollingshead) for the weekly Billboard Hot 100 chart data
- [MusicBrainz](https://musicbrainz.org), the [Cover Art Archive](https://coverartarchive.org), Deezer and iTunes for catalog metadata and artwork

## Disclaimer

gamut is an independent project and is not affiliated with, endorsed by or sponsored by YouTube, Google, Shazam, Apple, Deezer, Billboard or any other third party mentioned here. All trademarks and album artwork belong to their respective owners. gamut does not host or distribute any audio. You are responsible for using it in accordance with the terms of the services it connects to and the laws where you live.

## License

gamut is licensed under the **GNU Affero General Public License v3.0**. See [LICENSE](LICENSE) for the full text.

You are free to use, study, modify and share it, provided that derivative works, including those offered over a network, are released under the same license.

<br>

<div align="center">

Made with love by [@serptail](https://github.com/serptail)

<sub>The gamut name, wordmark and ribbon mark in <code>gamut-brandkit/</code> identify the project.</sub>

</div>
