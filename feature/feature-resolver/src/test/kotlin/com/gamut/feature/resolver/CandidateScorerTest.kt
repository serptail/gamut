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
}
