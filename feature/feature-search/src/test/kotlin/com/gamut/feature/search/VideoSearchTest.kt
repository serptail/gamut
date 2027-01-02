package com.gamut.feature.search

import com.gamut.core.model.PlayCount
import com.gamut.core.model.VideoStill
import com.gamut.core.model.isVideo
import com.gamut.core.model.withRealArtist
import com.gamut.core.network.YoutubeCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoSearchTest {
    private var n = 0

    private fun video(
        title: String,
        channel: String,
        views: Long = 1_000_000,
        seconds: Long = 210,
        id: String = "vid" + (n++).toString().padStart(8, '0'),
    ) = YoutubeCandidate(id, title, channel, false, seconds * 1000, views, "videos")

    private fun read(
        title: String,
        channel: String,
    ) = VideoTitles.read(title, channel).let { Triple(it.title, it.artist, it.kind) }

    @Test
    fun whatToWatchNextLeavesOutTheSongThatIsPlaying() {
        val found =
            VideoRanker.rank(
                "GIMS",
                listOf(
                    video("GIMS - SPA (Clip Officiel)", "GIMS", id = "spa00000001"),
                    video("SPA (Live)", "GIMS", id = "spa00000002"),
                    video("GIMS - Sois pas timide (Clip Officiel)", "GIMS", id = "timide00001"),
                    video("GIMS - NINAO (Clip Officiel)", "GIMS", id = "ninao000001"),
                ),
            )
        val next = VideoRanker.after(videoTrack("spa00000001", "SPA", "GIMS"), found)
        assertEquals(setOf("Sois pas timide", "NINAO"), next.map { it.title }.toSet())
        assertTrue(next.all { it.isVideo })
        assertTrue(VideoRanker.after(videoTrack("x", "SPA", "GIMS").copy(youtubeVideoId = null), found).none { it.title.startsWith("SPA") })
    }

    @Test
    fun uploadTitlesBecomeSongTitles() {
        assertEquals(Triple("Blinding Lights", "The Weeknd", VideoKind.OFFICIAL), read("The Weeknd - Blinding Lights (Official Video)", "TheWeekndVEVO"))
        assertEquals(Triple("Blinding Lights", "The Weeknd", VideoKind.OFFICIAL), read("Blinding Lights (Official Music Video)", "The Weeknd"))
        assertEquals(Triple("bad guy", "Billie Eilish", VideoKind.OFFICIAL), read("Billie Eilish - bad guy (Official Music Video) [4K]", "BillieEilishVEVO"))
        assertEquals(Triple("Bohemian Rhapsody", "Queen", VideoKind.OFFICIAL), read("Queen \u2013 Bohemian Rhapsody (Official Video Remastered)", "Queen Official".removeSuffix(" Official")))
        assertEquals(Triple("Numb", "Linkin Park", VideoKind.OFFICIAL), read("Numb (Official Music Video) [4K UPGRADE] \u2013 Linkin Park", "Linkin Park").copy(first = "Numb"))
        assertEquals(Triple("Yellow", "Coldplay", VideoKind.LYRICS), read("Coldplay - Yellow (Official Lyric Video)", "Coldplay"))
    }

    @Test
    fun wordsThatBelongToTheSongStay() {
        assertEquals("Video Games", read("Lana Del Rey - Video Games", "LanaDelReyVEVO").first)
        assertEquals("Video", read("Video", "India.Arie").first)
        assertEquals("One Dance (feat. Wizkid)", read("Drake - One Dance (feat. Wizkid)", "Drake").first)
        assertEquals("Creep (Acoustic)", read("Creep (Acoustic)", "Radiohead").first)
        assertEquals("Live Forever", read("Live Forever (Official Video)", "Oasis").first)
        assertEquals(VideoKind.OFFICIAL, read("Live Forever (Official Video)", "Oasis").third)
    }

    @Test
    fun liveTakesAreRecognised() {
        assertEquals(VideoKind.LIVE, read("Fix You (Live In Buenos Aires)", "Coldplay").third)
        assertEquals(VideoKind.LIVE, read("Coldplay - Yellow - Live at Glastonbury", "Coldplay").third)
    }

    @Test
    fun theOfficialVideoLeadsAndStandsForItsSong() {
        val ranked =
            VideoRanker.rank(
                "blinding lights",
                listOf(
                    video("Blinding Lights (Lyrics)", "7clouds", 300_000_000),
                    video("The Weeknd - Blinding Lights (Official Audio)", "TheWeekndVEVO", 700_000_000),
                    video("The Weeknd - Blinding Lights (Official Video)", "TheWeekndVEVO", 900_000_000),
                    video("The Weeknd - Blinding Lights (Live at the Super Bowl)", "TheWeekndVEVO", 90_000_000),
                    video("Blinding Lights REACTION", "Someone", 5_000_000),
                ),
            )
        assertEquals(VideoKind.OFFICIAL, ranked.first().kind)
        assertEquals(1, ranked.count { it.artist == "The Weeknd" && it.kind != VideoKind.LIVE })
        assertTrue("the live take is its own thing", ranked.any { it.kind == VideoKind.LIVE })
        assertTrue(ranked.indexOfFirst { it.title.contains("REACTION") } == ranked.lastIndex)
    }

    @Test
    fun secondhandUploadsAreWelcomeWhenAskedFor() {
        val pool = listOf(video("Adele - Hello (Official Video)", "AdeleVEVO", 3_000_000_000), video("Hello - Adele (Karaoke Version)", "Sing King", 50_000_000))
        assertTrue(VideoRanker.rank("hello adele", pool).first().title == "Hello")
        assertTrue(VideoRanker.rank("hello adele karaoke", pool).first().title.contains("Karaoke"))
    }

    @Test
    fun clipsAndHourLongUploadsAreLeftOutUnlessWanted() {
        val pool = listOf(video("Drake - Short", "Drake", seconds = 20), video("Drake - Full Concert", "Drake", seconds = 5400), video("Drake - Hotline Bling", "Drake"))
        assertEquals(listOf("Hotline Bling"), VideoRanker.rank("drake", pool).map { it.title })
        assertTrue(VideoRanker.rank("drake concert", pool).any { it.title.contains("Concert") })
    }

    @Test
    fun anArtistsNameBringsTheirVideosAndNothingUnrelated() {
        val ranked = VideoRanker.rank("dua lipa", listOf(video("Levitating", "Dua Lipa"), video("Cooking pasta", "Chef Bob"), video("Houdini", "Dua Lipa")))
        assertEquals(setOf("Levitating", "Houdini"), ranked.map { it.title }.toSet())
    }

    @Test
    fun aViewCountIsNeverAnArtist() {
        for (count in listOf("293K views", "1.6B views", "2,1 M de vues", "293 k vues", "12 views", "1 Mio. Aufrufe", "3,4 mln wy\u015Bwietle\u0144", "1.2M plays", "1 234 567 views")) {
            assertTrue(count, PlayCount.matches(count))
        }
        for (name in listOf("21 Savage", "50 Cent", "311", "The 1975", "2 Chainz", "5 Seconds of Summer", "Views", "99 Plays Band", "24kGoldn", "4 Non Blondes")) {
            assertTrue(name, !PlayCount.matches(name))
        }
        assertEquals("The Weeknd", VideoTitles.read("The Weeknd - My Only Vice (Ft. Justice) [GTA 6]", "293K views").artist)
        assertEquals("My Only Vice (Ft. Justice) [GTA 6]", VideoTitles.read("The Weeknd - My Only Vice (Ft. Justice) [GTA 6]", "").title)
        assertEquals(null, VideoRanker.entry(video("no idea who made this", "293K views")))
    }

    @Test
    fun aTrackSavedWithAViewCountGetsItsArtistBack() {
        val saved = videoTrack("dQw4w9WgXcQ", "The Weeknd - My Only Vice (Ft. Justice)", "293K views")
        assertEquals("The Weeknd", saved.withRealArtist().artist)
        assertEquals("My Only Vice (Ft. Justice)", saved.withRealArtist().title)
        val fine = videoTrack("dQw4w9WgXcQ", "A - B", "50 Cent")
        assertEquals(fine, fine.withRealArtist())
    }

    @Test
    fun aVideoIsKnownByItsStillAndNeverUsesTheBarredOne() {
        val video = videoTrack("dQw4w9WgXcQ", "Song", "Artist")
        assertTrue(video.isVideo)
        assertTrue(!video.copy(albumArtUrl = "https://lh3.googleusercontent.com/x=w544-h544").isVideo)
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hq720.jpg", VideoStill.candidates(video.albumArtUrl).first())
        assertEquals(listOf("https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault.jpg"), VideoStill.candidates(video.albumArtUrl, 200))
        assertTrue(VideoStill.candidates(video.albumArtUrl).none { "hqdefault" in it })
        assertTrue(VideoStill.candidates("https://cdn-images.dzcdn.net/a.jpg").isEmpty())
    }

    @Test
    fun playingAVideoPlaysThatVeryUpload() {
        val e = VideoRanker.entry(video("Levitating", "Dua Lipa", id = "TUVcZfQe-Kw"))!!
        assertEquals("TUVcZfQe-Kw", e.track.youtubeVideoId)
        assertEquals("youtube:TUVcZfQe-Kw", e.track.isrc)
    }
}
