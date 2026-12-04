package com.gamut.onboarding.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.gamut.core.model.Track
import com.gamut.feature.library.LibraryRepository
import com.gamut.feature.resolver.ApplicationScope
import com.gamut.onboarding.applemusic.AppleMusicLinks
import com.gamut.onboarding.deezer.DeezerLinks
import com.gamut.onboarding.spotify.ExportFile
import com.gamut.onboarding.spotify.SpotifyExportParser
import com.gamut.onboarding.spotify.SpotifyLinks
import com.gamut.onboarding.spotify.SpotifyPaging
import com.gamut.onboarding.ytmusic.YtAuthException
import com.gamut.onboarding.ytmusic.YtMusicClient
import com.gamut.onboarding.ytmusic.YtMusicLibraryReader
import com.gamut.onboarding.ytmusic.YtMusicLinks
import com.gamut.onboarding.ytmusic.YtSession
import com.gamut.onboarding.ytmusic.clearYouTubeLogin
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

enum class ImportSource { Spotify, YouTubeMusic, AppleMusic, Deezer }

sealed interface ImportState {
    data object Idle : ImportState

    data class Reading(
        val what: String,
        val source: ImportSource? = null,
    ) : ImportState

    data class Matching(
        val done: Int,
        val total: Int,
        val current: String?,
        val playlist: String? = null,
        val source: ImportSource? = null,
    ) : ImportState

    data class Done(
        val playlists: Int,
        val songs: Int,
        val missed: Int,
        val cancelled: Boolean,
        val unreadable: Int = 0,
        val source: ImportSource? = null,
        val missedTracks: List<MissedTrack> = emptyList(),
        val repeated: Int = 0,
        val unavailable: Int = 0,
    ) : ImportState

    data class Failed(
        val message: String,
        val source: ImportSource? = null,
    ) : ImportState
}

@Singleton
class LibraryImporter
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val resolver: TrackResolver,
        private val library: LibraryRepository,
        private val reports: ImportReportStore,
        @ApplicationScope private val appScope: CoroutineScope,
    ) {
        private val mutableState = MutableStateFlow<ImportState>(ImportState.Idle)
        val state: StateFlow<ImportState> = mutableState

        private val http =
            OkHttpClient
                .Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build()

        @Volatile private var job: Job? = null

        fun startFromFiles(uris: List<Uri>) {
            if (uris.isEmpty() || job?.isActive == true) return
            mutableState.value = ImportState.Reading("your files", ImportSource.Spotify)
            job =
                appScope
                    .launch(Dispatchers.IO) {
                        val found =
                            try {
                                val files = uris.flatMap { readFiles(it) }
                                withContext(Dispatchers.Default) { SpotifyExportParser.parse(files) }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                mutableState.value = ImportState.Failed("Couldn\u2019t read those files.", ImportSource.Spotify)
                                return@launch
                            }
                        run(
                            found,
                            ImportSource.Spotify,
                            emptyMessage = "No songs found in those files. Pick the Spotify .zip, the Playlist .json files, or Exportify .csv files.",
                        )
                    }.also(::resetReadingOnCancel)
        }

        fun startFromSpotifyLinks(text: String) {
            if (job?.isActive == true) return
            val direct = SpotifyLinks.parse(text)
            val short = SpotifyLinks.shortLinks(text)
            if (direct.isEmpty() && short.isEmpty()) {
                mutableState.value =
                    ImportState.Failed(
                        "No Spotify links found. Paste links that look like open.spotify.com/playlist/\u2026",
                        ImportSource.Spotify,
                    )
                return
            }
            mutableState.value = ImportState.Reading("your Spotify links", ImportSource.Spotify)
            job =
                appScope
                    .launch(Dispatchers.IO) {
                        val refs = LinkedHashMap<String, SpotifyLinks.Ref>()
                        direct.forEach { refs.putIfAbsent(it.kind.path + it.id, it) }
                        var unreadable = 0
                        for (link in short) {
                            ensureActive()
                            val ref = resolveShortLink(link)
                            if (ref == null) unreadable++ else refs.putIfAbsent(ref.kind.path + ref.id, ref)
                        }
                        val playlists = ArrayList<ImportPlaylist>()
                        refs.values.forEachIndexed { index, ref ->
                            ensureActive()
                            mutableState.value =
                                ImportState.Reading(
                                    if (refs.size ==
                                        1
                                    ) {
                                        "your playlist"
                                    } else {
                                        "playlist ${index + 1} of ${refs.size}"
                                    },
                                    ImportSource.Spotify,
                                )
                            val playlist = fetchSpotifyPage(ref)
                            if (playlist == null) unreadable++ else playlists += playlist
                        }
                        if (playlists.isEmpty()) {
                            mutableState.value =
                                ImportState.Failed(
                                    "Couldn\u2019t read ${if (unreadable == 1) "that link" else "those links"}. " +
                                        "Only public playlists and albums can be imported from a link. For private ones, use your Spotify data download.",
                                    ImportSource.Spotify,
                                )
                            return@launch
                        }
                        run(
                            ImportLibrary(playlists, emptyList()),
                            ImportSource.Spotify,
                            emptyMessage = "Those playlists are empty.",
                            unreadable = unreadable,
                        )
                    }.also(::resetReadingOnCancel)
        }

        fun startFromYouTubeLinks(text: String) {
            if (job?.isActive == true) return
            val ids = YtMusicLinks.parse(text)
            if (ids.isEmpty()) {
                mutableState.value =
                    ImportState.Failed(
                        "No YouTube Music playlist links found. Paste links that look like music.youtube.com/playlist?list=\u2026",
                        ImportSource.YouTubeMusic,
                    )
                return
            }
            mutableState.value = ImportState.Reading("your YouTube Music links", ImportSource.YouTubeMusic)
            job =
                appScope
                    .launch(Dispatchers.IO) {
                        val reader = YtMusicLibraryReader(YtMusicClient(http, YtSession.anonymous()))
                        val playlists = ArrayList<ImportPlaylist>()
                        var unreadable = 0
                        ids.forEachIndexed { index, id ->
                            ensureActive()
                            mutableState.value =
                                ImportState.Reading(
                                    if (ids.size ==
                                        1
                                    ) {
                                        "your playlist"
                                    } else {
                                        "playlist ${index + 1} of ${ids.size}"
                                    },
                                    ImportSource.YouTubeMusic,
                                )
                            val playlist =
                                try {
                                    reader.readPlaylist(id)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Log.w(TAG, "couldn't read YouTube Music playlist: ${e::class.java.name}: ${e.message}")
                                    null
                                }
                            if (playlist == null) unreadable++ else playlists += playlist
                        }
                        if (playlists.isEmpty()) {
                            mutableState.value =
                                ImportState.Failed(
                                    "Couldn\u2019t read ${if (unreadable == 1) "that link" else "those links"}. " +
                                        "Only public or unlisted playlists can be imported from a link, and you need to be online.",
                                    ImportSource.YouTubeMusic,
                                )
                            return@launch
                        }
                        run(
                            ImportLibrary(playlists, emptyList()),
                            ImportSource.YouTubeMusic,
                            emptyMessage = "Those playlists are empty.",
                            unreadable = unreadable,
                        )
                    }.also(::resetReadingOnCancel)
        }

        fun startFromAppleMusicLinks(text: String) {
            if (job?.isActive == true) return
            val refs = AppleMusicLinks.parse(text)
            if (refs.isEmpty()) {
                mutableState.value =
                    ImportState.Failed(
                        "No Apple Music links found. Paste links that look like music.apple.com/us/playlist/\u2026",
                        ImportSource.AppleMusic,
                    )
                return
            }
            mutableState.value = ImportState.Reading("your Apple Music links", ImportSource.AppleMusic)
            job =
                appScope
                    .launch(Dispatchers.IO) {
                        val playlists = ArrayList<ImportPlaylist>()
                        var unreadable = 0
                        refs.forEachIndexed { index, ref ->
                            ensureActive()
                            mutableState.value =
                                ImportState.Reading(
                                    if (refs.size ==
                                        1
                                    ) {
                                        "your playlist"
                                    } else {
                                        "playlist ${index + 1} of ${refs.size}"
                                    },
                                    ImportSource.AppleMusic,
                                )
                            val playlist = fetchAppleMusicPage(ref)
                            if (playlist == null) unreadable++ else playlists += playlist
                        }
                        if (playlists.isEmpty()) {
                            mutableState.value =
                                ImportState.Failed(
                                    "Couldn\u2019t read ${if (unreadable == 1) "that link" else "those links"}. " +
                                        "Only public playlists and albums can be imported from a link, and you need to be online.",
                                    ImportSource.AppleMusic,
                                )
                            return@launch
                        }
                        run(
                            ImportLibrary(playlists, emptyList()),
                            ImportSource.AppleMusic,
                            emptyMessage = "Those playlists are empty.",
                            unreadable = unreadable,
                        )
                    }.also(::resetReadingOnCancel)
        }

        fun startFromDeezerLinks(text: String) {
            if (job?.isActive == true) return
            val direct = DeezerLinks.parse(text)
            val short = DeezerLinks.shortLinks(text)
            if (direct.isEmpty() && short.isEmpty()) {
                mutableState.value =
                    ImportState.Failed(
                        "No Deezer links found. Paste links that look like deezer.com/playlist/\u2026",
                        ImportSource.Deezer,
                    )
                return
            }
            mutableState.value = ImportState.Reading("your Deezer links", ImportSource.Deezer)
            job =
                appScope
                    .launch(Dispatchers.IO) {
                        val refs = LinkedHashMap<String, DeezerLinks.Ref>()
                        direct.forEach { refs.putIfAbsent(it.kind.path + it.id, it) }
                        var unreadable = 0
                        for (link in short) {
                            ensureActive()
                            val ref = resolveDeezerShortLink(link)
                            if (ref == null) unreadable++ else refs.putIfAbsent(ref.kind.path + ref.id, ref)
                        }
                        val playlists = ArrayList<ImportPlaylist>()
                        refs.values.forEachIndexed { index, ref ->
                            ensureActive()
                            mutableState.value =
                                ImportState.Reading(
                                    if (refs.size == 1) "your playlist" else "playlist ${index + 1} of ${refs.size}",
                                    ImportSource.Deezer,
                                )
                            val playlist = fetchDeezerPlaylist(ref)
                            if (playlist == null) unreadable++ else playlists += playlist
                        }
                        if (playlists.isEmpty()) {
                            mutableState.value =
                                ImportState.Failed(
                                    "Couldn\u2019t read ${if (unreadable == 1) "that link" else "those links"}. " +
                                        "Only public playlists and albums can be imported from a link, and you need to be online.",
                                    ImportSource.Deezer,
                                )
                            return@launch
                        }
                        run(
                            ImportLibrary(playlists, emptyList()),
                            ImportSource.Deezer,
                            emptyMessage = "Those playlists are empty.",
                            unreadable = unreadable,
                        )
                    }.also(::resetReadingOnCancel)
        }

        fun startFromYouTubeMusic(session: YtSession) {
            if (job?.isActive == true) return
            mutableState.value = ImportState.Reading("your YouTube Music library", ImportSource.YouTubeMusic)
            job =
                appScope
                    .launch(Dispatchers.IO) {
                        val found =
                            try {
                                YtMusicLibraryReader(YtMusicClient(http, session)).read { what ->
                                    mutableState.value = ImportState.Reading(what, ImportSource.YouTubeMusic)
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: YtAuthException) {
                                mutableState.value =
                                    ImportState.Failed(
                                        "YouTube Music didn\u2019t accept that sign-in. Try again and wait for YouTube Music to load before tapping Import.",
                                        ImportSource.YouTubeMusic,
                                    )
                                return@launch
                            } catch (e: IOException) {
                                mutableState.value =
                                    ImportState.Failed(
                                        "Couldn\u2019t reach YouTube Music. Check your connection and try again.",
                                        ImportSource.YouTubeMusic,
                                    )
                                return@launch
                            } catch (e: Exception) {
                                mutableState.value =
                                    ImportState.Failed("Couldn\u2019t read your YouTube Music library.", ImportSource.YouTubeMusic)
                                return@launch
                            } finally {
                                clearYouTubeLogin()
                            }
                        run(
                            found,
                            ImportSource.YouTubeMusic,
                            emptyMessage = "Your YouTube Music library looks empty. Liked songs and playlists are what get imported.",
                        )
                    }.also(::resetReadingOnCancel)
        }

        fun cancel() {
            job?.cancel()
        }

        private fun resetReadingOnCancel(launched: Job) {
            launched.invokeOnCompletion { cause ->
                if (cause is CancellationException) mutableState.update { if (it is ImportState.Reading) ImportState.Idle else it }
            }
        }

        fun acknowledge() {
            mutableState.update { if (it is ImportState.Done || it is ImportState.Failed) ImportState.Idle else it }
        }

        private suspend fun run(
            found: ImportLibrary,
            source: ImportSource,
            emptyMessage: String,
            unreadable: Int = 0,
        ) {
            if (found.isEmpty) {
                mutableState.value = ImportState.Failed(emptyMessage, source)
                return
            }
            resolver.reset()
            val progress = AtomicInteger()
            val stats = MatchStats()
            var playlists = 0
            var songs = 0
            var missed = 0
            var repeated = 0
            val unavailable = found.playlists.sumOf { it.skipped }
            val missedTracks = ArrayList<MissedTrack>()

            fun done(cancelled: Boolean) =
                ImportState.Done(
                    playlists = playlists,
                    songs = songs,
                    missed = missed,
                    cancelled = cancelled,
                    unreadable = unreadable,
                    source = source,
                    missedTracks = missedTracks.toList(),
                    repeated = repeated,
                    unavailable = unavailable,
                )

            mutableState.value = ImportState.Matching(0, found.trackCount, null, source = source)
            try {
                for (playlist in found.playlists) {
                    val seen = HashSet<String>()
                    var playlistId: Long? = null
                    var added = 0
                    var playlistRepeated = 0
                    val playlistMissed = ArrayList<MissedTrack>()
                    for (batch in playlist.tracks.chunked(BATCH)) {
                        val resolved = matchAll(batch, found.trackCount, progress, stats, playlist.name)
                        val fresh = ArrayList<Track>()
                        resolved.forEachIndexed { i, resolution ->
                            when (resolution) {
                                is Resolution.Matched -> {
                                    if (seen.add(keyOf(resolution.track))) {
                                        fresh += resolution.track
                                    } else {
                                        playlistRepeated++
                                    }
                                }

                                Resolution.NotFound, Resolution.CouldntCheck -> {
                                    val miss = missOf(batch[i], playlist.name, resolution)
                                    playlistMissed += miss
                                    missedTracks += miss
                                    missed++
                                }
                            }
                        }
                        if (fresh.isEmpty()) continue
                        val id =
                            playlistId ?: library.createPlaylist(playlist.name).also {
                                playlistId = it
                                playlists++
                            }
                        fresh.forEach { library.appendTrack(id, it) }
                        songs += fresh.size
                        added += fresh.size
                    }
                    repeated += playlistRepeated
                    playlistId?.let {
                        reports.save(
                            it,
                            ImportReport(
                                source = source,
                                requested = playlist.tracks.size + playlist.skipped,
                                added = added,
                                missed = playlistMissed,
                                repeated = playlistRepeated,
                                unavailable = playlist.skipped,
                            ),
                        )
                    }
                }
                if (found.liked.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    val likedSeen = HashSet<String>()
                    var position = 0
                    for (batch in found.liked.chunked(BATCH)) {
                        val resolved = matchAll(batch, found.trackCount, progress, stats, null)
                        resolved.forEachIndexed { index, resolution ->
                            when (resolution) {
                                is Resolution.Matched -> {
                                    if (likedSeen.add(keyOf(resolution.track))) {
                                        library.addFavorite(resolution.track, now - position * 1_000L)
                                        songs++
                                    } else {
                                        repeated++
                                    }
                                }

                                Resolution.NotFound, Resolution.CouldntCheck -> {
                                    missed++
                                    missedTracks += missOf(batch[index], null, resolution)
                                }
                            }
                            position++
                        }
                    }
                }
                Log.d(
                    TAG,
                    "import finished: ${found.trackCount} read, ${stats.summary()}, " +
                        "$repeated repeats skipped, $unavailable unavailable at the source, $songs added to $playlists playlists",
                )
                mutableState.value = done(cancelled = false)
            } catch (e: CancellationException) {
                mutableState.value = done(cancelled = true)
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "import stopped: ${e::class.java.name}: ${e.message}", e)
                mutableState.value =
                    if (songs > 0) {
                        done(cancelled = true)
                    } else {
                        ImportState.Failed("Couldn\u2019t add the songs to your library.", source)
                    }
            }
        }

        private fun missOf(
            track: ImportTrack,
            playlist: String?,
            resolution: Resolution,
        ) = MissedTrack(
            title = track.title,
            artist = track.artist,
            playlist = playlist,
            reason = if (resolution is Resolution.CouldntCheck) MissReason.CouldntCheck else MissReason.NotFound,
        )

        private class MatchStats {
            private val exact = AtomicInteger()
            private val byLength = AtomicInteger()
            private val wider = AtomicInteger()
            private val notFound = AtomicInteger()
            private val couldntCheck = AtomicInteger()

            fun count(resolution: Resolution) {
                when (resolution) {
                    is Resolution.Matched -> {
                        when (resolution.how) {
                            Resolution.Match.Exact -> exact
                            Resolution.Match.ByTitleAndLength -> byLength
                            Resolution.Match.Wider -> wider
                        }.incrementAndGet()
                    }

                    Resolution.NotFound -> {
                        notFound.incrementAndGet()
                    }

                    Resolution.CouldntCheck -> {
                        couldntCheck.incrementAndGet()
                    }
                }
            }

            fun summary() =
                "${exact.get()} exact, ${byLength.get()} by title and length, ${wider.get()} via wider search, " +
                    "${notFound.get()} not found, ${couldntCheck.get()} couldn't be checked"
        }

        private fun keyOf(track: Track): String = "${track.isrc}".ifBlank { "${track.title}|${track.artist}".lowercase() }

        private suspend fun matchAll(
            tracks: List<ImportTrack>,
            total: Int,
            progress: AtomicInteger,
            stats: MatchStats,
            playlist: String?,
        ): List<Resolution> =
            coroutineScope {
                val gate = Semaphore(PARALLEL)
                tracks
                    .map { wanted ->
                        async {
                            gate.withPermit {
                                val resolution = resolveWithRecheck(wanted)
                                stats.count(resolution)
                                val done = progress.incrementAndGet()
                                mutableState.update {
                                    if (it is ImportState.Matching) {
                                        it.copy(done = done, total = total, current = wanted.title, playlist = playlist)
                                    } else {
                                        it
                                    }
                                }
                                resolution
                            }
                        }
                    }.awaitAll()
            }

        private suspend fun resolveWithRecheck(wanted: ImportTrack): Resolution {
            val first = resolver.resolve(wanted)
            if (first !is Resolution.CouldntCheck) return first
            delay(RECHECK_DELAY_MS)
            return resolver.resolve(wanted)
        }

        private fun fetchSpotifyPage(ref: SpotifyLinks.Ref): ImportPlaylist? {
            repeat(2) {
                try {
                    val html =
                        http.newCall(browserRequest(ref.embedUrl)).execute().use { response ->
                            if (response.isSuccessful) response.body?.string() else null
                        }
                    if (html != null) {
                        val page = SpotifyLinks.parseEmbedPage(html) ?: return null
                        if (ref.kind != SpotifyLinks.Kind.Playlist || page.tracks.size < SpotifyPaging.EMBED_LIMIT) return page
                        val token = SpotifyLinks.embedToken(html) ?: return page
                        val rest =
                            try {
                                SpotifyPaging.fetchRemaining(http, ref.id, token, page.tracks.size, BROWSER_USER_AGENT)
                            } catch (e: Exception) {
                                Log.w(TAG, "couldn't read past the first ${page.tracks.size} songs: ${e.message}")
                                emptyList()
                            }
                        return page.copy(tracks = page.tracks + rest)
                    }
                } catch (_: IOException) {
                }
            }
            return null
        }

        private fun fetchAppleMusicPage(ref: AppleMusicLinks.Ref): ImportPlaylist? {
            repeat(2) {
                try {
                    val html =
                        http.newCall(browserRequest(ref.pageUrl)).execute().use { response ->
                            if (response.isSuccessful) response.body?.string() else null
                        }
                    if (html != null) {
                        val page = AppleMusicLinks.parsePage(html, ref.kind)
                        val ids = AppleMusicLinks.songIds(html)
                        if (ids.isNotEmpty() && (page == null || ids.size > page.tracks.size)) {
                            val looked = lookupAppleSongs(ids, ref.storefront)
                            if (looked.size > (page?.tracks?.size ?: 0)) {
                                return ImportPlaylist(page?.name ?: AppleMusicLinks.pageTitle(html, ref.kind), looked)
                            }
                        }
                        return page
                    }
                } catch (_: IOException) {
                }
            }
            return null
        }

        private fun lookupAppleSongs(
            ids: List<String>,
            storefront: String,
        ): List<ImportTrack> {
            val byId = HashMap<String, ImportTrack>()
            for (country in listOf(storefront, "us").distinct()) {
                val missing = ids.distinct().filter { it !in byId }
                if (missing.isEmpty()) break
                for (chunk in missing.chunked(APPLE_LOOKUP_CHUNK)) {
                    try {
                        val body =
                            http.newCall(browserRequest(AppleMusicLinks.lookupUrl(chunk, country))).execute().use { response ->
                                if (response.isSuccessful) response.body?.string() else null
                            } ?: continue
                        AppleMusicLinks.parseLookup(body).forEach { (id, track) -> byId[id] = track }
                    } catch (e: IOException) {
                        Log.w(TAG, "Apple Music song lookup failed: ${e.message}")
                    }
                }
            }
            return ids.mapNotNull { byId[it] }
        }

        private fun fetchDeezerJson(url: String): String? {
            repeat(2) {
                try {
                    val body =
                        http.newCall(browserRequest(url)).execute().use { response ->
                            if (response.isSuccessful) response.body?.string() else null
                        }
                    if (body != null) return body
                } catch (_: IOException) {
                }
            }
            return null
        }

        private fun fetchDeezerPlaylist(ref: DeezerLinks.Ref): ImportPlaylist? {
            val header = DeezerLinks.parseHeader(fetchDeezerJson(ref.apiUrl) ?: return null) ?: return null
            val fallbackName = if (ref.kind == DeezerLinks.Kind.Album) "Deezer album" else "Deezer playlist"
            val tracks = ArrayList<ImportTrack>()
            var index = 0
            while (index < DEEZER_MAX_TRACKS) {
                val page = DeezerLinks.parseTracks(fetchDeezerJson(ref.tracksUrl(index)) ?: break, header.name) ?: break
                if (page.rawCount == 0) break
                tracks += page.tracks
                index += page.rawCount
                val total = page.total ?: header.trackCount
                if (total != null && index >= total) break
            }
            if (tracks.isEmpty()) return null
            return ImportPlaylist(header.name ?: fallbackName, tracks)
        }

        private fun resolveDeezerShortLink(link: String): DeezerLinks.Ref? =
            try {
                http.newCall(browserRequest(link)).execute().use { response ->
                    DeezerLinks.parse(response.request.url.toString()).firstOrNull()
                        ?: DeezerLinks.parse(response.body?.string().orEmpty()).firstOrNull()
                }
            } catch (_: IOException) {
                null
            }

        private fun resolveShortLink(link: String): SpotifyLinks.Ref? =
            try {
                http.newCall(browserRequest(link)).execute().use { response ->
                    SpotifyLinks.parse(response.request.url.toString()).firstOrNull()
                        ?: SpotifyLinks.parse(response.body?.string().orEmpty()).firstOrNull()
                }
            } catch (_: IOException) {
                null
            }

        private fun browserRequest(url: String) =
            Request
                .Builder()
                .url(url)
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()

        private fun readFiles(uri: Uri): List<ExportFile> {
            val name = displayName(uri)
            val input = context.contentResolver.openInputStream(uri) ?: return emptyList()
            return input.use { stream ->
                if (name.lowercase().endsWith(".zip")) {
                    SpotifyExportParser.unzip(stream)
                } else {
                    listOf(ExportFile(name, readLimited(stream)))
                }
            }
        }

        private fun readLimited(stream: java.io.InputStream): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(16 * 1024)
            var total = 0
            while (total < MAX_FILE_BYTES) {
                val n = stream.read(chunk)
                if (n < 0) break
                out.write(chunk, 0, n)
                total += n
            }
            return out.toByteArray()
        }

        private fun displayName(uri: Uri): String {
            val fromProvider =
                try {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                } catch (_: Exception) {
                    null
                }
            return fromProvider ?: uri.lastPathSegment.orEmpty()
        }

        private companion object {
            const val TAG = "GamutImport"

            const val PARALLEL = 4

            const val BATCH = 24

            const val RECHECK_DELAY_MS = 4_000L

            const val APPLE_LOOKUP_CHUNK = 150
            const val DEEZER_MAX_TRACKS = 5_000
            const val MAX_FILE_BYTES = 64 * 1024 * 1024
            const val BROWSER_USER_AGENT =
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"
        }
    }
