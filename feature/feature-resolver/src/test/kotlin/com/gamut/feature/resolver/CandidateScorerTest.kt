package com.gamut.feature.resolver

import com.gamut.core.model.ResolutionMethod
import com.gamut.core.model.Track
import com.gamut.core.network.YoutubeCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CandidateScorerTest {
    private val scorer = CandidateScorer()
    private val track = Track(isrc = "USUG11904206", title = "Blinding Lights", artist = "The Weeknd", durationMs = 200_000L)

    private fun candidate(
        id: String,
        title: String,
        channel: String,
        topic: Boolean = false,
        durationMs: Long = 200_000L,
        views: Long = 1_000L,
        catalog: Boolean = false,
    ) = YoutubeCandidate(
        videoId = id,
        title = title,
        channelName = channel,
        channelIsTopicChannel = topic,
        durationMs = durationMs,
        viewCount = views,
        category = "songs",
        isMusicCatalog = catalog,
    )

    private fun scoreOf(c: YoutubeCandidate) = scorer.rank(listOf(c), track).single().score

    @Test
    fun topicChannelUploadOutranksAFanCover() {
        val cover = candidate("cover", "Blinding Lights (Cover)", "Some Guy", views = 5_000_000)
        val topic = candidate("topic", "Blinding Lights", "The Weeknd - Topic", topic = true)

        val ranked = scorer.rank(listOf(cover, topic), track)

        assertEquals("topic", ranked.first().candidate.videoId)
        assertEquals("topic", scorer.selectBest(listOf(cover, topic), track)?.youtubeVideoId)
    }

    @Test
    fun aVeryPopularCoverDoesNotBeatTheRealThing() {
        val cover = candidate("cover", "Blinding Lights (Cover)", "Some Guy", views = 9_000_000_000)
        val real = candidate("real", "Blinding Lights", "The Weeknd - Topic", topic = true, views = 10)

        assertEquals("real", scorer.rank(listOf(cover, real), track).first().candidate.videoId)
    }

    @Test
    fun unrelatedResultsAreRejectedRatherThanPlayedAnyway() {
        val other = candidate("other", "Completely Different Song", "Other Channel")

        assertNull(scorer.selectBest(listOf(other), track))
    }

    @Test
    fun theRightTitleByTheWrongArtistIsRejected() {
        val wrongArtist = candidate("wrong", "Blinding Lights", "Someone Else")
        val rightArtist = candidate("right", "Blinding Lights", "The Weeknd")

        assertNull(scorer.selectBest(listOf(wrongArtist), track))
        assertEquals("right", scorer.rank(listOf(wrongArtist, rightArtist), track).first().candidate.videoId)
    }

    @Test
    fun anEmptyCandidateListGivesNoSource() {
        assertNull(scorer.selectBest(emptyList(), track))
        assertTrue(scorer.rank(emptyList(), track).isEmpty())
    }

    @Test
    fun aWrongLengthIsPunishedHard() {
        val exact = candidate("exact", "Blinding Lights", "The Weeknd - Topic", topic = true, durationMs = 200_000L)
        val far = candidate("far", "Blinding Lights", "The Weeknd - Topic", topic = true, durationMs = 260_000L)

        assertTrue(scoreOf(exact) - scoreOf(far) > 0.6)
    }

    @Test
    fun anUnknownLengthIsNeutralNotAPenalty() {
        val exact = candidate("exact", "Blinding Lights", "The Weeknd - Topic", topic = true, durationMs = 200_000L)
        val unknown = candidate("unknown", "Blinding Lights", "The Weeknd - Topic", topic = true, durationMs = 0L)
        val far = candidate("far", "Blinding Lights", "The Weeknd - Topic", topic = true, durationMs = 260_000L)

        assertTrue(scoreOf(exact) > scoreOf(unknown))
        assertTrue(scoreOf(unknown) > scoreOf(far))
    }

    @Test
    fun aCatalogSongOrTopicChannelIsReportedAsTopicChannel() {
        val topic = candidate("t", "Blinding Lights", "The Weeknd - Topic", topic = true)
        val catalog = candidate("c", "Blinding Lights", "The Weeknd", catalog = true)

        assertEquals(ResolutionMethod.TOPIC_CHANNEL, scorer.selectBest(listOf(topic), track)?.resolutionMethod)
        assertEquals(ResolutionMethod.TOPIC_CHANNEL, scorer.selectBest(listOf(catalog), track)?.resolutionMethod)
    }

    @Test
    fun anOrdinaryOfficialVideoIsReportedAsAHardFilterMatch() {
        val video = candidate("v", "The Weeknd - Blinding Lights (Official Video)", "TheWeekndVEVO")

        val best = scorer.selectBest(listOf(video), track)

        assertNotNull(best)
        assertEquals(ResolutionMethod.HARD_FILTER, best?.resolutionMethod)
        assertTrue(scoreOf(video) >= CandidateScorer.ACCEPT)
    }

    @Test
    fun confidenceNeverExceedsOne() {
        val perfect = candidate("p", "Blinding Lights", "The Weeknd - Topic", topic = true, catalog = true)

        val best = scorer.selectBest(listOf(perfect), track)

        assertTrue(scoreOf(perfect) > 1.0)
        assertEquals(1f, best?.confidenceScore)
    }

    @Test
    fun aDerivativeWordThatIsPartOfTheRealTitleIsNotHeldAgainstIt() {
        val live = Track(isrc = "GBAYE9400123", title = "Live Forever", artist = "Oasis", durationMs = 276_000L)
        val real = candidate("real", "Live Forever", "Oasis - Topic", topic = true, durationMs = 276_000L)

        assertTrue(scorer.rank(listOf(real), live).single().score >= CandidateScorer.ACCEPT)
    }

    @Test
    fun aKaraokeVersionIsPenalisedBeyondItsExtraWords() {
        val genuine = candidate("genuine", "Blinding Lights", "The Weeknd - Topic", topic = true)
        val karaoke = candidate("karaoke", "Blinding Lights (Karaoke Version)", "The Weeknd - Topic", topic = true)

        assertTrue(scoreOf(genuine) - scoreOf(karaoke) > 0.3)
    }

    @Test
    fun aRemixOfTheRightSongIsNotPickedOverTheOriginal() {
        val remix = candidate("remix", "Blinding Lights (Remix)", "The Weeknd - Topic", topic = true)
        val original = candidate("orig", "Blinding Lights", "The Weeknd - Topic", topic = true)

        assertEquals("orig", scorer.rank(listOf(remix, original), track).first().candidate.videoId)
    }

    @Test
    fun nonLatinTitlesAndArtistsAreMatched() {
        val russian = Track(isrc = "RUA012300001", title = "Каждый раз", artist = "Монеточка", durationMs = 200_000L)
        val right = candidate("right", "Каждый раз", "Монеточка - Topic", topic = true)
        val other = candidate("other", "Совсем другая песня", "Другой канал")

        assertEquals("right", scorer.selectBest(listOf(other, right), russian)?.youtubeVideoId)
        assertNull(scorer.selectBest(listOf(other), russian))
    }

    private fun song(
        isrc: String,
        title: String,
        artist: String,
    ) = Track(isrc = isrc, title = title, artist = artist, durationMs = 200_000L)

    @Test
    fun titlesWrittenWithoutSpacesAreMatchedInsideLongerUploadTitles() {
        // Chinese, Japanese and Thai titles are often glued to the artist or to "MV" with no space in between.
        val cases =
            listOf(
                Triple(song("TWA012300001", "告白氣球", "周杰倫"), "周杰倫告白氣球MV", "夜曲 完整版"),
                Triple(song("JPA012300001", "夜に駆ける", "YOASOBI"), "YOASOBI夜に駆ける公式", "怪物 歌詞付き"),
                Triple(song("THA012300001", "ไปไหนก็ไป", "ลิปตา"), "เพลงไปไหนก็ไปลิปตา", "เพลงอื่นทั้งหมด"),
            )
        for ((wanted, uploadTitle, otherTitle) in cases) {
            val upload = candidate("upload", uploadTitle, "Some Channel")
            val other = candidate("other", otherTitle, "Other Channel")

            assertEquals("upload", scorer.selectBest(listOf(other, upload), wanted)?.youtubeVideoId)
            assertTrue(scorer.rank(listOf(upload), wanted).single().score >= CandidateScorer.ACCEPT)
            assertNull(scorer.selectBest(listOf(other), wanted))
        }
    }

    @Test
    fun aKaraokeUploadInAnotherScriptIsPenalised() {
        val russian = song("RUA012300001", "Каждый раз", "Монеточка")
        val genuine = candidate("genuine", "Каждый раз", "Монеточка - Topic", topic = true)
        val karaoke = candidate("karaoke", "Каждый раз (Караоке)", "Монеточка - Topic", topic = true)

        val gap = scorer.rank(listOf(genuine), russian).single().score - scorer.rank(listOf(karaoke), russian).single().score
        assertTrue(gap > 0.3)
    }

    @Test
    fun aSongWrittenInAnotherScriptIsFoundOnAChannelNamedInLatinLetters() {
        val russian = song("RUA012300001", "Каждый раз", "Монеточка")
        val mixed = candidate("mixed", "MONETOCHKA - Каждый раз (official video)", "MONETOCHKA")
        val latin = candidate("latin", "Monetochka - Kazhdyy raz", "Monetochka")
        val unrelated = candidate("unrelated", "Metallica - One", "Metallica")

        assertTrue(scorer.rank(listOf(mixed), russian).single().score >= CandidateScorer.ACCEPT)
        assertTrue(scorer.rank(listOf(latin), russian).single().score >= CandidateScorer.ACCEPT)
        assertNull(scorer.selectBest(listOf(unrelated), russian))
    }

    @Test
    fun aNumericTitleByANonLatinArtistMatchesTheLatinChannel() {
        val ninety = song("RUA012300002", "90", "Монеточка")
        val upload = candidate("upload", "MONETOCHKA - 90", "MONETOCHKA")

        assertTrue(scorer.rank(listOf(upload), ninety).single().score >= CandidateScorer.ACCEPT)
    }

    @Test
    fun koreanSongsMatchBothNativeAndRomanizedUploads() {
        val korean = song("KRA012300001", "봄날", "방탄소년단")
        val native = candidate("native", "방탄소년단 - 봄날", "HYBE LABELS")
        val romanized = candidate("roman", "Bangtansonyeondan Bomnal", "Bangtansonyeondan")

        assertTrue(scorer.rank(listOf(native), korean).single().score >= CandidateScorer.ACCEPT)
        assertTrue(scorer.rank(listOf(romanized), korean).single().score >= CandidateScorer.ACCEPT)
    }

    @Test
    fun aKaraokeMarkerInEitherScriptCarriesTheFullPenalty() {
        val russian = song("RUA012300001", "Каждый раз", "Монеточка")
        fun scoreOf(c: YoutubeCandidate) = scorer.rank(listOf(c), russian).single().score

        val plainNative = scoreOf(candidate("a", "Каждый раз", "Монеточка - Topic", topic = true))
        val karaokeNative = scoreOf(candidate("b", "Каждый раз (Караоке)", "Монеточка - Topic", topic = true))
        val plainLatin = scoreOf(candidate("c", "Kazhdyj raz", "Monetochka"))
        val karaokeLatin = scoreOf(candidate("d", "Kazhdyj raz karaoke", "Monetochka"))

        assertTrue(plainNative - karaokeNative > 0.35)
        assertTrue(plainLatin - karaokeLatin > 0.35)
    }

    @Test
    fun releaseDecorationsOnTheCatalogTitleDoNotStopAMatch() {
        val remaster = song("GBA012300001", "Blinding Lights - Remastered 2011", "The Weeknd")
        val withFeature = song("GBA012300002", "Song Of Mine (feat. Drake)", "Artist")

        assertTrue(
            scorer.rank(listOf(candidate("a", "Blinding Lights", "The Weeknd - Topic", topic = true)), remaster).single().score >=
                CandidateScorer.ACCEPT,
        )
        assertTrue(
            scorer.rank(listOf(candidate("b", "Song Of Mine", "Artist - Topic", topic = true)), withFeature).single().score >=
                CandidateScorer.ACCEPT,
        )
    }

    @Test
    fun aVersionThatChangesTheRecordingIsStillToldApartFromTheOriginal() {
        val taylors = song("USA012300001", "Love Story (Taylor's Version)", "Taylor Swift")
        val original = candidate("original", "Love Story", "Taylor Swift - Topic", topic = true)
        val rerecord = candidate("rerecord", "Love Story (Taylor's Version)", "Taylor Swift - Topic", topic = true)

        assertEquals("rerecord", scorer.rank(listOf(original, rerecord), taylors).first().candidate.videoId)
    }

    @Test
    fun aDistinctiveTitleAtTheExactLengthIsPlayableEvenWhenTheUploaderIsNotTheArtist() {
        val obscure = song("GBA012300003", "Everything Is Not What It Seems", "Obscure Band")
        val label = candidate("label", "Everything Is Not What It Seems", "Some Label Records")
        val offLength = label.copy(videoId = "offlength", durationMs = 212_000L)

        val best = scorer.selectBest(listOf(label), obscure)

        assertNotNull(best)
        assertTrue(best!!.confidenceScore < CandidateScorer.ACCEPT) // playable, but not remembered as a good match
        assertNull(scorer.selectBest(listOf(offLength), obscure))
    }

    @Test
    fun aShortTitleByTheWrongArtistIsStillRejectedAtTheExactLength() {
        val wrongArtist = candidate("wrong", "Blinding Lights", "Someone Else", durationMs = 200_000L)

        assertNull(scorer.selectBest(listOf(wrongArtist), track))
    }

    @Test
    fun anIntroOnAnOfficialVideoNoLongerSinksAPerfectMatch() {
        val video = candidate("v", "The Weeknd - Blinding Lights (Official Video)", "TheWeekndVEVO", durationMs = 230_000L)
        val wrongArtistSameLength = candidate("w", "Blinding Lights", "Someone Else", durationMs = 230_000L)

        assertNotNull(scorer.selectBest(listOf(video), track))
        assertNull(scorer.selectBest(listOf(wrongArtistSameLength), track))
    }
}
