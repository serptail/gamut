package com.gamut.feature.search

import com.gamut.core.common.TrackIdentity
import com.gamut.core.database.FavoriteDao
import com.gamut.core.database.FollowDao
import com.gamut.core.database.RecentDao
import com.gamut.core.database.TrackDao
import com.gamut.core.database.toDomain
import com.gamut.core.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

internal class LocalSong(
    val track: Track,
    val favorite: Boolean,
    val playedAtMs: Long?,
) {
    val title = SearchKey(track.title)
    val artist = SearchKey(track.artist)
    val both = SearchKey("${track.title} ${track.artist}")
}

internal class LocalArtist(
    val suggestion: Suggestion.Artist,
) {
    val name = SearchKey(suggestion.name)
}

internal object LocalMatcher {
    private const val MAX_SONGS = 6
    private const val MAX_ARTISTS = 3

    private const val BY_ARTIST = 20

    fun songs(
        typed: SearchKey,
        songs: List<LocalSong>,
    ): List<Suggestion.Song> =
        songs
            .mapNotNull { s ->
                val namesIt = typed.words.size > 1 && typed.words.any { t -> s.title.words.any { it.startsWith(t) } }
                val byTitle = maxOf(Relevance.of(typed, s.title), if (namesIt) Relevance.of(typed, s.both) - 5 else 0)
                val byArtist = if (s.favorite || s.playedAtMs != null) Relevance.of(typed, s.artist) - BY_ARTIST else 0
                maxOf(byTitle, byArtist).takeIf { it >= SuggestionRanker.MIN_ENTITY_SCORE }?.let { s to it }
            }.sortedWith(
                compareByDescending<Pair<LocalSong, Int>> { it.second }
                    .thenByDescending { it.first.favorite }
                    .thenByDescending { it.first.playedAtMs ?: 0L },
            ).take(MAX_SONGS)
            .map { (s, _) -> s.toSuggestion() }

    fun artists(
        typed: SearchKey,
        artists: List<LocalArtist>,
    ): List<Suggestion.Artist> =
        artists
            .map { it to Relevance.of(typed, it.name) }
            .filter { it.second >= SuggestionRanker.MIN_ENTITY_SCORE }
            .sortedByDescending { (a, r) -> r + a.suggestion.affinity * 10 }
            .take(MAX_ARTISTS)
            .map { it.first.suggestion }

    private fun LocalSong.toSuggestion() =
        Suggestion.Song(
            title = track.title,
            artist = track.artist,
            imageUrl = track.albumArtUrl,
            rank = 0L,
            explicit = track.isExplicit == true,
            track = track,
            videoId = track.youtubeVideoId,
            favorite = favorite,
            playedAtMs = playedAtMs,
        )
}

@Singleton
class LocalIndex
    @Inject
    constructor(
        private val follows: FollowDao,
        private val favorites: FavoriteDao,
        private val recents: RecentDao,
        private val tracks: TrackDao,
        private val taste: TasteRepository,
    ) {
        private class Snapshot(
            val songs: List<LocalSong>,
            val artists: List<LocalArtist>,
            val atMs: Long,
        )

        @Volatile private var snapshot: Snapshot? = null

        internal suspend fun matching(typed: String): List<Suggestion> =
            withContext(Dispatchers.Default) {
                val now = current() ?: return@withContext emptyList()
                val key = SearchKey(typed)
                LocalMatcher.artists(key, now.artists) + LocalMatcher.songs(key, now.songs)
            }

        suspend fun favouriteArtists(limit: Int): List<Suggestion.Artist> =
            withContext(Dispatchers.Default) {
                current()?.artists.orEmpty().map { it.suggestion }.filter { !it.imageUrl.isNullOrBlank() }.take(limit)
            }

        private suspend fun current(): Snapshot? {
            val held = snapshot
            if (held != null && System.currentTimeMillis() - held.atMs < FRESH_MS) return held
            return try {
                build().also { snapshot = it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                held
            }
        }

        private suspend fun build(): Snapshot {
            val liked = favorites.observeTracks().first()
            val plays = recents.plays(PLAYS)
            val playedAt = plays.associate { it.track.isrc to it.playedAtEpochMs }
            val likedIds = liked.mapTo(HashSet()) { it.isrc }
            val songs =
                (liked + plays.map { it.track } + tracks.observeAll().first())
                    .distinctBy { it.isrc }
                    .take(MAX_SONGS)
                    .map { LocalSong(it.toDomain(), it.isrc in likedIds, playedAt[it.isrc]) }

            taste.clear()
            val ranked = taste.artists()
            val top = ranked.maxOfOrNull { it.score }?.coerceAtLeast(0.01) ?: 1.0
            val followed = follows.all()
            val photos = followed.associate { TrackIdentity.fold(it.name) to it.imageUrl }
            val covers = HashMap<String, String?>()
            plays.forEach { covers.putIfAbsent(TrackIdentity.fold(TasteRepository.leadName(it.track.artist)), it.track.albumArtUrl) }
            val artists =
                ranked.map { a ->
                    LocalArtist(
                        Suggestion.Artist(
                            name = a.name,
                            imageUrl = TrackIdentity.fold(a.name).let { photos[it] ?: covers[it] },
                            artistId = -1L,
                            fans = 0L,
                            followed = a.followed,
                            affinity = (a.score / top).coerceIn(0.0, 1.0),
                        ),
                    )
                }
            val named = artists.mapTo(HashSet()) { it.name.folded }
            val rest =
                followed
                    .map { LocalArtist(Suggestion.Artist(it.name, it.imageUrl, -1L, 0L, followed = true)) }
                    .filter { it.name.folded !in named }
            return Snapshot(songs, artists + rest, System.currentTimeMillis())
        }

        private companion object {
            const val FRESH_MS = 20_000L
            const val PLAYS = 200
            const val MAX_SONGS = 8_000
        }
    }
