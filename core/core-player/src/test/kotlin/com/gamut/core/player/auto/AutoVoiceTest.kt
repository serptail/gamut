package com.gamut.core.player.auto

import com.gamut.core.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoVoiceTest {
    private val playlists =
        listOf(PlaylistRef(1, "Workout"), PlaylistRef(2, "Gym Workout 2024"), PlaylistRef(3, "Road Trip"), PlaylistRef(4, "Chill"))

    private fun plan(
        query: String = "",
        focus: VoiceFocus = VoiceFocus.ANY,
        title: String = "",
        artist: String = "",
        album: String = "",
        playlist: String = "",
    ) = VoiceResolver.plan(VoiceRequest(query, focus, title, artist, album, playlist), playlists)

    private fun track(
        title: String,
        artist: String,
        album: String? = null,
    ) = Track(isrc = "$title|$artist", title = title, artist = artist, album = album, durationMs = 1000)

    @Test
    fun emptyRequestMeansAnythingShuffled() {
        assertEquals(VoicePlan.Anything(true), plan())
        assertEquals(VoicePlan.Anything(true), plan("   "))
        assertEquals(VoicePlan.Anything(true), plan("shuffle"))
    }

    @Test
    fun builtInListsAreRecognizedInNaturalPhrases() {
        assertEquals(VoicePlan.BuiltIn(BuiltInList.FAVORITES, false), plan("my favorite songs"))
        assertEquals(VoicePlan.BuiltIn(BuiltInList.FAVORITES, false), plan("liked songs"))
        assertEquals(VoicePlan.BuiltIn(BuiltInList.FAVORITES, true), plan("shuffle my favourites"))
        assertEquals(VoicePlan.BuiltIn(BuiltInList.RECENTS, false), plan("recently played"))
        assertEquals(VoicePlan.BuiltIn(BuiltInList.DOWNLOADS, false), plan("my downloads"))
        assertEquals(VoicePlan.BuiltIn(BuiltInList.DOWNLOADS, true), plan("shuffle offline music"))
    }

    @Test
    fun playlistsMatchByExactNameFuzzyOnlyWhenAsked() {
        assertEquals(VoicePlan.Playlist(PlaylistRef(1, "Workout"), false), plan("workout"))
        assertEquals(VoicePlan.Playlist(PlaylistRef(3, "Road Trip"), false), plan("my road trip playlist"))
        assertEquals(VoicePlan.Playlist(PlaylistRef(4, "Chill"), false), plan(playlist = "chill"))
        assertTrue(plan("gym") is VoicePlan.Search)
        assertEquals(VoicePlan.Playlist(PlaylistRef(2, "Gym Workout 2024"), false), plan("gym playlist"))
    }

    @Test
    fun fuzzyPlaylistPrefersTheTighterName() {
        assertEquals(VoicePlan.Playlist(PlaylistRef(1, "Workout"), false), plan("workout", focus = VoiceFocus.PLAYLIST))
    }

    @Test
    fun aPlaylistNamedLikeABuiltInWins() {
        val own = listOf(PlaylistRef(9, "Favorites"))
        val plan = VoiceResolver.plan(VoiceRequest(query = "favorites"), own)
        assertEquals(VoicePlan.Playlist(PlaylistRef(9, "Favorites"), false), plan)
    }

    @Test
    fun songRequestsUseTheStructuredFieldsOverTheNoisyQuery() {
        val plan = plan("blinding lights by the weeknd", VoiceFocus.SONG, title = "Blinding Lights", artist = "The Weeknd")
        assertEquals("Blinding Lights The Weeknd", (plan as VoicePlan.Search).text)
    }

    @Test
    fun anUnknownPlaylistFocusFallsBackToSearch() {
        assertTrue(plan("nonexistent mix", focus = VoiceFocus.PLAYLIST) is VoicePlan.Search)
    }

    @Test
    fun sanitizeCapsAndCleansExternalText() {
        assertEquals("a b", VoiceQuery.sanitize("  a\u0000\n  b "))
        assertEquals(VoiceQuery.MAX_CHARS, VoiceQuery.sanitize("x".repeat(500)).length)
        assertEquals("", VoiceQuery.sanitize(null))
    }

    @Test
    fun exactTitleAndArtistBeatsALooseMatch() {
        val tracks =
            listOf(
                track("Blinding Lights (Cover)", "Some Band"),
                track("Blinding Lights", "The Weeknd"),
                track("Starboy", "The Weeknd"),
            )
        val request = VoiceRequest(title = "Blinding Lights", artist = "The Weeknd")
        val ranked = VoiceRanker.rank(tracks, request, "Blinding Lights The Weeknd")
        assertEquals("Blinding Lights", ranked.first().title)
        assertEquals("The Weeknd", ranked.first().artist)
    }

    @Test
    fun theArtistFieldAloneSeparatesSameNamedSongs() {
        val tracks = listOf(track("Creep", "Stone Temple Pilots"), track("Creep", "Radiohead"))
        val ranked = VoiceRanker.rank(tracks, VoiceRequest(title = "Creep", artist = "Radiohead"), "")
        assertEquals("Radiohead", ranked.first().artist)
    }

    @Test
    fun theTitleFieldAloneSeparatesSongsOfOneArtist() {
        val tracks = listOf(track("Karma Police", "Radiohead"), track("Creep", "Radiohead"))
        val ranked = VoiceRanker.rank(tracks, VoiceRequest(title = "Creep", artist = "Radiohead"), "")
        assertEquals("Creep", ranked.first().title)
    }

    @Test
    fun tiesKeepTheSearchEnginesOrder() {
        val tracks = listOf(track("Song A", "X"), track("Song B", "X"), track("Song C", "X"))
        assertEquals(tracks, VoiceRanker.rank(tracks, VoiceRequest(), ""))
    }

    @Test
    fun artistRequestsQueueOnlyThatArtist() {
        val tracks = listOf(track("Creep", "Radiohead"), track("Creep", "Stone Temple Pilots"), track("Karma Police", "Radiohead"))
        val selected = VoiceRanker.select(tracks, VoiceRequest(focus = VoiceFocus.ARTIST, artist = "Radiohead"), "Radiohead")
        assertEquals(listOf("Radiohead", "Radiohead"), selected.map { it.artist })
    }

    @Test
    fun artistFilterFallsBackWhenNothingMatches() {
        val tracks = listOf(track("A", "One"), track("B", "Two"))
        val selected = VoiceRanker.select(tracks, VoiceRequest(focus = VoiceFocus.ARTIST, artist = "Nobody"), "Nobody")
        assertEquals(2, selected.size)
    }

    @Test
    fun punctuationAndAccentsDoNotBreakMatching() {
        val tracks = listOf(track("Other", "Z"), track("Thunderstruck", "AC/DC"), track("Svefn-g-englar", "Sigur Rós"))
        val acdc = VoiceRanker.select(tracks, VoiceRequest(focus = VoiceFocus.ARTIST, artist = "ACDC"), "ACDC")
        assertEquals(listOf("AC/DC"), acdc.map { it.artist })
        val sigur = VoiceRanker.select(tracks, VoiceRequest(focus = VoiceFocus.ARTIST, artist = "sigur ros"), "sigur ros")
        assertEquals(listOf("Sigur Rós"), sigur.map { it.artist })
    }

    @Test
    fun albumRequestsQueueThatAlbum() {
        val tracks = listOf(track("T1", "A", "Kid A"), track("T2", "A", "Amnesiac"), track("T3", "A", "Kid A"))
        val selected = VoiceRanker.select(tracks, VoiceRequest(focus = VoiceFocus.ALBUM, album = "Kid A"), "Kid A")
        assertEquals(listOf("T1", "T3"), selected.map { it.title })
    }
}
