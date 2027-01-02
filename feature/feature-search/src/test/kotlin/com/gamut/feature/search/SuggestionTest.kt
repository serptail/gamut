package com.gamut.feature.search

import com.gamut.core.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionTest {
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun artist(
        name: String,
        fans: Long = 0,
        id: Long = 1,
        followed: Boolean = false,
        youtube: Boolean = false,
    ) = Suggestion.Artist(name, null, id, fans, followed, fromYoutube = youtube)

    private fun song(
        title: String,
        artist: String,
        rank: Long = 0,
    ) = Suggestion.Song(title, artist, null, rank, false)

    private fun saved(
        title: String,
        artist: String,
        favorite: Boolean = false,
        played: Long? = null,
    ) = LocalSong(Track(isrc = "$title|$artist", title = title, artist = artist, durationMs = 200_000L), favorite, played)

    private fun rank(
        typed: String,
        remote: RemoteSuggestions = RemoteSuggestions(),
        history: List<HistoryItem> = emptyList(),
    ) = SuggestionRanker.rank(typed, history, remote, now = now)

    private fun entities(vararg e: Suggestion) = RemoteSuggestions(entities = e.toList())

    @Test
    fun betterMatchesStandHigher() {
        val order = listOf("Drake", "Drake Bell", "Nick Drake", "Mandrake")
        val scores = order.map { Relevance.of("drake", it) }
        assertEquals(scores.sortedDescending(), scores)
        assertEquals(scores.distinct(), scores)
        assertEquals(0, Relevance.of("drake", "Adele"))
    }

    @Test
    fun spacingAccentsAndPunctuationAreForgiven() {
        for ((typed, name) in listOf("badbunny" to "Bad Bunny", "ac dc" to "AC/DC", "acdc" to "AC/DC", "beyonce" to "Beyonc\u00E9", "jayz" to "JAY-Z", "sigur ros" to "Sigur R\u00F3s")) {
            assertTrue("$typed -> $name: ${Relevance.of(typed, name)}", Relevance.of(typed, name) >= 84)
        }
    }

    @Test
    fun smallSlipsStillFindTheName() {
        for ((typed, name) in listOf("the weeknf" to "The Weeknd", "kendrik lamar" to "Kendrick Lamar", "billie elish" to "Billie Eilish", "blindng lights" to "Blinding Lights", "eminen" to "Eminem")) {
            val r = Relevance.of(typed, name)
            assertTrue("$typed -> $name: $r", r in SuggestionRanker.MIN_ENTITY_SCORE..69)
        }
        assertEquals("three letters are too few to guess from", 0, Relevance.of("dre", "Ado"))
    }

    @Test
    fun latinTypingFindsNamesInOtherScripts() {
        assertTrue(Relevance.of("kino", "\u041A\u0438\u043D\u043E") >= 84)
        assertTrue(Relevance.of("monetochka", "\u041C\u043E\u043D\u0435\u0442\u043E\u0447\u043A\u0430") >= 84)
    }

    @Test
    fun aFavouriteWinsACloseCallButNotAgainstWhatWasTyped() {
        val close = rank("bl", entities(song("Blue", "X", 900_000), Suggestion.Song("Blank", "Y", null, 0, false, favorite = true)))
        assertEquals("Blank", (close.first() as Suggestion.Song).title)
        val exact = rank("drake", entities(artist("Drake", 30_000_000), artist("Drakeo the Ruler", followed = true, id = 2)))
        assertEquals("Drake", (exact.first() as Suggestion.Artist).name)
    }

    @Test
    fun theSameThingFromSeveralSourcesIsOneRowThatKnowsIt() {
        val track = Track(isrc = "x", title = "Blinding Lights", artist = "The Weeknd", durationMs = 200_000L)
        val rows =
            rank(
                "blinding",
                entities(
                    Suggestion.Song("Blinding Lights", "The Weeknd", "mine", 0, false, track = track, favorite = true),
                    song("Blinding Lights", "The Weeknd", 999_000),
                    Suggestion.Song("Blinding Lights", "The Weeknd", "yt", 0, true, fromYoutube = true, videoId = "4NRXx6U8ABQ"),
                ),
            )
        val only = rows.filterIsInstance<Suggestion.Song>().single()
        assertEquals(track, only.track)
        assertEquals(999_000L, only.rank)
        assertEquals("4NRXx6U8ABQ", only.videoId)
        assertTrue(only.favorite && only.explicit)
    }

    @Test
    fun aFollowedArtistKeepsTheFollowAndGainsTheCatalogueEntry() {
        val rows = rank("dra", entities(artist("drake", id = -1, followed = true), artist("Drake", 30_000_000, id = 246791), artist("Drake", 12, id = 9)))
        val only = rows.filterIsInstance<Suggestion.Artist>().single()
        assertEquals(246791L, only.artistId)
        assertTrue(only.followed)
    }

    @Test
    fun aSearchRowThatOnlyRepeatsAnArtistIsLeftOut() {
        val rows = rank("dra", RemoteSuggestions(listOf("drake", "drake songs"), listOf(artist("Drake", 30_000_000))))
        assertEquals(listOf("drake songs"), rows.filterIsInstance<Suggestion.Text>().map { it.text })
    }

    @Test
    fun whatWasPickedBeforeComesFirstNextTime() {
        val remote = entities(artist("Drake", 30_000_000), artist("Dr. Dre", 9_000_000, id = 2), artist("Dragonette", 90_000, id = 3))
        assertEquals("Drake", (rank("dr", remote).first() as Suggestion.Artist).name)
        var log = emptyList<HistoryItem>()
        repeat(3) { log = HistoryLog.add(log, HistoryItem(HistoryKind.ARTIST, "Dr. Dre", typed = "dr"), now - day) }
        assertEquals("Dr. Dre", (rank("dr", remote, log).first() as Suggestion.Artist).name)
        val old = log.map { it.copy(usedAtMs = now - 400 * day) }
        assertEquals("and a habit long dropped is forgotten", "Drake", (rank("dr", remote, old).first() as Suggestion.Artist).name)
    }

    @Test
    fun anAbbreviationIsLearnedEvenThoughNoServiceKnowsIt() {
        val log = HistoryLog.add(emptyList(), HistoryItem(HistoryKind.ARTIST, "Bad Bunny", id = "10583405", typed = "bb"), now)
        assertEquals("Bad Bunny", (rank("bb", history = log).first() as Suggestion.Artist).name)
        assertTrue(rank("zz", history = log).isEmpty())
    }

    @Test
    fun theHistoryKeepsOneOfEachNewestFirstAndSurvivesSaving() {
        var log = emptyList<HistoryItem>()
        log = HistoryLog.add(log, HistoryItem(HistoryKind.SONG, "One Dance", "Drake", "art", typed = "one dance"), 1)
        log = HistoryLog.add(log, HistoryItem(HistoryKind.QUERY, "chill\u001Fmix", typed = "chill"), 2)
        log = HistoryLog.add(log, HistoryItem(HistoryKind.SONG, "One Dance", "Drake", null, typed = "one"), 3)
        assertEquals(listOf("One Dance", "chill\u001Fmix"), log.map { it.title })
        assertEquals(2, log.first().count)
        assertEquals("one", log.first().typed)
        assertEquals("the picture isn't lost", "art", log.first().imageUrl)
        val back = HistoryLog.decode(HistoryLog.encode(log))
        assertEquals(log.first(), back.first())
        assertEquals("chill mix", back[1].title)
        assertTrue(HistoryLog.decode("").isEmpty() && HistoryLog.decode("junk\u001Ewords").isEmpty())
        repeat(200) { log = HistoryLog.add(log, HistoryItem(HistoryKind.QUERY, "query $it"), it.toLong()) }
        assertEquals(HistoryLog.KEPT, log.size)
    }

    @Test
    fun ownSongsAreFoundByTitleArtistOrBothAndOnlyThen() {
        val shelf = listOf(saved("Passionfruit", "Drake", favorite = true), saved("Hotline Bling", "Drake"), saved("Hello", "Adele", played = now))
        fun found(q: String) = LocalMatcher.songs(SearchKey(q), shelf).map { it.title }
        assertEquals(listOf("Passionfruit"), found("passion"))
        assertEquals("only songs with a claim come up by artist", listOf("Passionfruit"), found("drake"))
        assertEquals(listOf("Hotline Bling"), found("hotline drake"))
        assertTrue(found("zzz").isEmpty())
    }

    @Test
    fun aBigLibraryIsSearchedWithinAKeystroke() {
        val shelf = (0 until 8_000).map { saved("Song number $it of many", "Artist ${it % 700}") }
        repeat(3) { LocalMatcher.songs(SearchKey("numbr"), shelf) }
        val start = System.nanoTime()
        LocalMatcher.songs(SearchKey("numbr 77"), shelf)
        val ms = (System.nanoTime() - start) / 1e6
        assertTrue("took $ms ms", ms < 250)
    }

    @Test
    fun theBestAnswerIsTheTopResultAndVideosGetTheirShelf() {
        val remote =
            RemoteSuggestions(
                listOf("drake gods plan"),
                listOf(artist("Drake", 30_000_000), song("God's Plan", "Drake", 900_000), Suggestion.Video("xpVfcZ0ZcFM", "God's Plan", "Drake", "1.6B views")),
            )
        val page = SuggestionRanker.page("drake", emptyList(), remote, now = now)
        assertEquals("Drake", (page.best as Suggestion.Artist).name)
        assertEquals("xpVfcZ0ZcFM", page.videos.single().videoId)
        assertTrue(page.rows.none { it is Suggestion.Video || it == page.best })
        assertNull("a vague match isn't put forward", SuggestionRanker.page("z", emptyList(), entities(song("Jazz", "Q")), now = now).best)
        val learned = HistoryLog.add(emptyList(), HistoryItem(HistoryKind.ARTIST, "Bad Bunny", typed = "bb"), now)
        assertEquals("Bad Bunny", (SuggestionRanker.page("bb", learned, RemoteSuggestions(), now = now).best as Suggestion.Artist).name)
    }

    @Test
    fun aPlayedVideoIsARowBesideItsSongAndNotOnTheShelfAgain() {
        val still = "https://i.ytimg.com/vi/xpVfcZ0ZcFM/hqdefault.jpg"
        val saved = Suggestion.Song("God's Plan", "Drake", still, 0, false, videoId = "xpVfcZ0ZcFM", playedAtMs = now)
        val page =
            SuggestionRanker.page(
                "gods plan",
                emptyList(),
                entities(saved, song("God's Plan", "Drake", 900_000), Suggestion.Video("xpVfcZ0ZcFM", "God's Plan", "Drake", "1.6B views")),
                now = now,
            )
        val songs = (listOfNotNull(page.best) + page.rows).filterIsInstance<Suggestion.Song>()
        assertEquals(2, songs.size)
        assertEquals(1, songs.count { it.isVideo })
        assertTrue(page.videos.isEmpty())
        assertEquals("Played recently \u00B7 Drake", SuggestionLabels.of(saved, now))
    }

    @Test
    fun nearlyEmptyNamesakesStayOutOfTheWayOfAHalfTypedName() {
        val rows = rank("the w", entities(artist("The W", 594, id = 1), artist("Thew", 54, id = 2), artist("The Weeknd", 30_000_000, id = 3), song("The Way I Are", "Timbaland", 800_000)))
        assertEquals("The Weeknd", (rows.first() as Suggestion.Artist).name)
        assertTrue(rows.indexOfFirst { it is Suggestion.Artist && it.name == "Thew" }.let { it < 0 || it > rows.indexOfFirst { r -> r is Suggestion.Song } })
    }

    @Test
    fun noKindCrowdsOutTheOthersAndEveryRowIsDifferent() {
        val remote =
            RemoteSuggestions(
                (1..10).map { "love song $it" },
                (1..10).map { artist("Love Artist $it", 1000, id = it.toLong()) } + (1..10).map { song("Love $it", "Singer $it") },
            )
        val rows = rank("love", remote)
        val budget = SuggestionPolicy.budget("love", false)
        assertTrue(rows.size <= budget.maxRows)
        assertTrue(rows.count { it is Suggestion.Text } in 1..budget.maxCompletions)
        assertTrue(rows.count { it is Suggestion.Song } in 1..budget.maxSongs)
        assertTrue(rows.count { it is Suggestion.Artist } in 1..budget.maxArtists)
        assertEquals(rows.size, rows.map { it.key }.toSet().size)
    }

    @Test
    fun askingForVideosAimsAtThem() {
        val remote = entities(song("Hotline Bling", "Drake", 900_000), Suggestion.Video("uxpDa-c-4Mc", "Hotline Bling", "Drake", "2B views"))
        for (q in listOf("hotline bling official video", "hotline bling mv", "video:hotline")) {
            val rows = rank(q, remote)
            assertTrue("$q -> $rows", rows.isNotEmpty() && rows.all { it is Suggestion.Video })
        }
        assertFalse(QueryParser.parse("video games").wantsVideo)
        assertFalse(QueryParser.parse("video").wantsVideo)
        assertEquals("hotline bling", QueryParser.parse("hotline bling music video").text)
        assertEquals(SearchScope.VIDEOS, QueryParser.parse("hotline bling music video").scope)
    }

    @Test
    fun aSlipGetsACorrectionAndAGoodSpellingDoesNot() {
        assertEquals("the weeknd", SpellCheck.correction("the weeknf", listOf("the weeknd", "the weeknd songs")))
        assertEquals("billie eilish", SpellCheck.correction("billie elish", listOf("billie eilish")))
        assertNull(SpellCheck.correction("the weeknd", listOf("the weeknd", "the weekend")))
        assertNull(SpellCheck.correction("blinding", listOf("blinding lights")))
        assertNull(SpellCheck.correction("abc", listOf("abd")))
        assertNull(SpellCheck.correction("radiohead", listOf("coldplay yellow")))
        assertNotNull(SpellCheck.correction("coldpley", listOf("coldplay")))
    }
}
