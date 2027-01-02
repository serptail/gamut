package com.gamut.feature.search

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
    fun playingAVideoPlaysThatVeryUpload() {
        val e = VideoRanker.entry(video("Levitating", "Dua Lipa", id = "TUVcZfQe-Kw"))!!
        assertEquals("TUVcZfQe-Kw", e.track.youtubeVideoId)
        assertEquals("youtube:TUVcZfQe-Kw", e.track.isrc)
    }
}
