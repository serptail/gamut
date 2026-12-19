package com.gamut.feature.search

import com.gamut.core.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchLogicTest {
    private fun track(
        title: String,
        artist: String,
        album: String? = null,
    ) = Track(isrc = "x:$title$artist", title = title, artist = artist, album = album, durationMs = 200_000L)

    private fun parse(q: String) = QueryParser.parse(q)

    @Test
    fun plainTextIsATopQuery() {
        val i = parse("blinding lights")
        assertEquals(SearchScope.TOP, i.scope)
        assertEquals("blinding lights", i.text)
        assertTrue(i.fields.isEmpty())
    }

    @Test
    fun operatorsAimAtAField() {
        val i = parse("artist:weeknd title:blinding")
        assertEquals("weeknd", i.fields[Field.ARTIST])
        assertEquals("blinding", i.fields[Field.TITLE])
        assertEquals("", i.text)
    }

    @Test
    fun quotedOperatorValuesStayTogether() {
        val i = parse("artist:\"the weeknd\" hurricane")
        assertEquals("the weeknd", i.fields[Field.ARTIST])
        assertEquals("hurricane", i.text)
    }

    @Test
    fun lyricsOperatorSwitchesToTheLyricsTab() {
        val i = parse("lyrics:\"i can't feel my face\"")
        assertEquals(SearchScope.LYRICS, i.scope)
        assertEquals("i can't feel my face", i.fields[Field.LYRICS])
    }

    @Test
    fun hashtagsResolveToVibesAndGenres() {
        val v = parse("#chill")
        assertEquals(listOf("chill"), v.vibes.map { it.id })
        assertEquals(SearchScope.VIBES, v.scope)
        assertTrue(v.isTagOnly)
        val g = parse("#rap")
        assertEquals(listOf("rap"), g.genres.map { it.id })
    }

    @Test
    fun vibeAndGenreOperators() {
        assertEquals("sad", parse("vibe:sad").vibes.single().id)
        assertEquals(116, parse("genre:hiphop").genres.single().deezerId)
        assertEquals(116, parse("type:\"hip hop\"").genres.single().deezerId)
    }

    @Test
    fun aMoodSentenceBecomesATagQuery() {
        val i = parse("sad songs")
        assertEquals("sad", i.vibes.single().id)
        assertTrue(i.isTagOnly)
        assertEquals("", i.text)
        assertEquals("workout", parse("workout playlist").vibes.single().id)
    }

    @Test
    fun aMoodWordAmongRealWordsStaysText() {
        val i = parse("sad drake")
        assertEquals("sad drake", i.text)
        assertTrue(i.vibes.isEmpty())
        assertEquals("sad", i.softVibes.single().id)
        assertFalse(i.isTagOnly)
    }

    @Test
    fun aSingleVocabularyWordThatIsAlsoAnArtistStillSearchesTheWord() {
        val i = parse("rock")
        assertEquals("rock", i.genres.single().id)
        assertTrue(i.isTagOnly)
    }

    @Test
    fun unknownTagsAndEmptyOperatorsFallBackToText() {
        assertEquals("zzz", parse("#zzz").text)
        assertEquals("artist:", parse("artist:").text)
        assertEquals(QueryIntent.EMPTY, parse("   "))
    }

    @Test
    fun exactAndPrefixAndTypoOrdering() {
        val exact = FuzzyScore.score("the weeknd", "The Weeknd")
        val prefix = FuzzyScore.score("the week", "The Weeknd")
        val typo = FuzzyScore.score("the weekend", "The Weeknd")
        val unrelated = FuzzyScore.score("the weeknd", "Adele")
        assertEquals(1.0, exact, 1e-9)
        assertTrue("prefix $prefix should beat typo $typo", prefix > typo)
        assertTrue("typo $typo should beat nothing", typo > 0.5)
        assertEquals(0.0, unrelated, 1e-9)
    }

    @Test
    fun wordOrderAndAccentsDoNotBreakAMatch() {
        assertTrue(FuzzyScore.score("swift taylor", "Taylor Swift") > 0.8)
        assertEquals(1.0, FuzzyScore.score("beyonce", "Beyoncé"), 1e-9)
    }

    @Test
    fun shortWordsGetNoTypoLeeway() {
        assertEquals(0.0, FuzzyScore.score("cat", "cut"), 1e-9)
    }

    @Test
    fun extraCandidateWordsCostALittle() {
        assertTrue(FuzzyScore.score("love", "Love") > FuzzyScore.score("love", "Love Me Like You Do Tonight"))
    }

    @Test
    fun nonLatinNamesMatch() {
        assertEquals(1.0, FuzzyScore.score("عمرو دياب", "عمرو دياب"), 1e-9)
        assertTrue(FuzzyScore.score("عمرو", "عمرو دياب") > 0.7)
    }

    @Test
    fun artistsRankByNameThenPopularity() {
        val intent = parse("drake")
        val ranked =
            OverviewRanker.rankArtists(
                intent,
                listOf(
                    ArtistEntry(1, "Drake Bell", null, 200_000),
                    ArtistEntry(2, "Drake", null, 30_000_000),
                    ArtistEntry(3, "Unrelated Person", null, 90_000_000),
                ),
            )
        assertEquals(listOf("Drake", "Drake Bell"), ranked.map { it.name })
    }

    @Test
    fun albumsDropRepeatedEditionsAndKeepThePlainOne() {
        val intent = parse("after hours")
        val ranked =
            OverviewRanker.rankAlbums(
                intent,
                listOf(
                    AlbumEntry(1, "After Hours (Deluxe)", "The Weeknd", null, "2020", "album"),
                    AlbumEntry(2, "After Hours", "The Weeknd", null, "2020", "album"),
                ),
            )
        assertEquals(listOf(2L), ranked.map { it.id })
    }

    @Test
    fun anArtistsAlbumsSurfaceEvenWithoutTheNameInTheTitle() {
        val artists = listOf(ArtistEntry(1, "The Weeknd", null, 40_000_000))
        val ranked =
            OverviewRanker.rankAlbums(
                parse("the weeknd"),
                listOf(AlbumEntry(9, "Starboy", "The Weeknd", null, "2016", "album"), AlbumEntry(8, "Random", "Someone Else", null, null, "album")),
                artists,
            )
        assertEquals(listOf(9L), ranked.map { it.id })
    }

    @Test
    fun playlistsForAVibeRankByTheVibeAndDropTinyOnes() {
        val ranked =
            OverviewRanker.rankPlaylists(
                parse("#chill"),
                listOf(
                    PlaylistEntry(1, "Chill Vibes", null, 80),
                    PlaylistEntry(2, "chill", null, 3),
                    PlaylistEntry(3, "Heavy Metal Mayhem", null, 60),
                ),
            )
        assertEquals(listOf(1L), ranked.map { it.id })
    }

    @Test
    fun anExactPopularArtistWinsTheTopSlot() {
        val artists = listOf(ArtistEntry(1, "Drake", null, 30_000_000))
        val songs = listOf(track("Hotline Bling", "Drake"), track("God's Plan", "Drake"))
        val top = OverviewRanker.pickTop(parse("drake"), songs, artists, emptyList(), emptyList())
        assertTrue(top is TopResult.OfArtist)
    }

    @Test
    fun anExactSongTitleBeatsAnObscureArtistWithThatName() {
        val artists = listOf(ArtistEntry(1, "Blinding Lights", null, 800))
        val songs = listOf(track("Blinding Lights", "The Weeknd"))
        val top = OverviewRanker.pickTop(parse("blinding lights"), songs, artists, emptyList(), emptyList())
        assertTrue("was $top", top is TopResult.OfSong)
    }

    @Test
    fun anAlbumTitleCanBeTheTopResult() {
        val albums = listOf(AlbumEntry(7, "Currents", "Tame Impala", null, "2015", "album"))
        val songs = listOf(track("Let It Happen", "Tame Impala", "Currents"))
        val top = OverviewRanker.pickTop(parse("currents"), songs, emptyList(), albums, emptyList())
        assertTrue("was $top", top is TopResult.OfAlbum)
    }

    @Test
    fun aMoodQueryTopsWithItsBestPlaylist() {
        val top = OverviewRanker.pickTop(parse("sad songs"), emptyList(), emptyList(), emptyList(), listOf(PlaylistEntry(5, "Sad Songs", null, 50)))
        assertTrue(top is TopResult.OfPlaylist)
    }

    @Test
    fun nothingConvincingMeansNoTopResult() {
        val songs = listOf(track("Something Else Entirely", "Nobody"))
        assertNull(OverviewRanker.pickTop(parse("zxqv"), songs, emptyList(), emptyList(), emptyList()))
    }

    @Test
    fun oneArtistCannotFillTheHeadOfTheList() {
        val drake = (1..8).map { track("D$it", "Drake") }
        val others = listOf(track("A", "Adele"), track("B", "Bruno Mars"), track("C", "Coldplay"))
        val out = OverviewRanker.diversify(drake + others)
        assertEquals(drake.size + others.size, out.size)
        val head = out.take(6)
        assertTrue(head.count { it.artist == "Drake" } <= OverviewRanker.MAX_PER_ARTIST_HEAD)
        assertTrue(head.any { it.artist == "Adele" })
    }

    @Test
    fun relatedSongsFollowDirectMatchesWithoutRepeats() {
        val direct = listOf(track("Blinding Lights", "The Weeknd"))
        val related = listOf(track("Blinding Lights", "The Weeknd"), track("Starboy", "The Weeknd"))
        val out = OverviewRanker.withRelated(direct, related)
        assertEquals(listOf("Blinding Lights", "Starboy"), out.map { it.title })
    }

    @Test
    fun pagesAppendWithoutMovingEarlierRowsAndStopOnAShortPage() {
        var list = PagedList<Int>()
        list = OverviewRanker.appendPage(list, listOf(1, 2, 3), requested = 3, rawCount = 3) { it.toString() }
        assertEquals(listOf(1, 2, 3), list.items)
        assertFalse(list.exhausted)
        assertEquals(3, list.nextIndex)
        list = OverviewRanker.appendPage(list, listOf(3, 4), requested = 3, rawCount = 3) { it.toString() }
        assertEquals(listOf(1, 2, 3, 4), list.items)
        assertFalse(list.exhausted)
        list = OverviewRanker.appendPage(list, listOf(5), requested = 3, rawCount = 1) { it.toString() }
        assertEquals(listOf(1, 2, 3, 4, 5), list.items)
        assertTrue(list.exhausted)
    }

    @Test
    fun aFilteredPageDoesNotEndTheList() {
        val list = OverviewRanker.appendPage(PagedList<Int>(), emptyList(), requested = 25, rawCount = 25) { it.toString() }
        assertFalse(list.exhausted)
    }

    private fun artistSuggestion(
        name: String,
        fans: Long,
    ) = Suggestion.Artist(name, null, 1, fans, false)

    @Test
    fun suggestionsAreHiddenBeforeTwoCharsAndAfterSubmit() {
        assertTrue(SuggestionPolicy.budget("a", submitted = false).hidden)
        assertTrue(SuggestionPolicy.budget("drake", submitted = true).hidden)
        assertFalse(SuggestionPolicy.budget("dr", submitted = false).hidden)
    }

    @Test
    fun longOrWordyQueriesStopGettingSuggestions() {
        assertTrue(SuggestionPolicy.budget("the weeknd blinding lights remix extended mix", false).hidden)
        assertTrue(SuggestionPolicy.budget("a b c d e f", false).hidden)
        assertFalse(SuggestionPolicy.budget("the weeknd", false).hidden)
    }

    @Test
    fun theBudgetShrinksAsTheQueryGetsMoreSpecific() {
        val short = SuggestionPolicy.budget("dr", false).maxRows
        val mid = SuggestionPolicy.budget("drake", false).maxRows
        val long = SuggestionPolicy.budget("drake god's plan", false).maxRows
        assertTrue("$short $mid $long", short > mid && mid > long)
    }

    @Test
    fun aDecisiveTopRowCollapsesThePanel() {
        assertTrue(SuggestionPolicy.isDecisive(5, listOf(120.0, 60.0, 55.0)))
        assertFalse(SuggestionPolicy.isDecisive(5, listOf(90.0, 85.0, 80.0)))
        assertFalse("too little typed", SuggestionPolicy.isDecisive(2, listOf(120.0, 10.0)))
    }

    @Test
    fun rankerHonoursTheBudgetAndSubmit() {
        val remote =
            RemoteSuggestions(
                completions = (1..8).map { "drake song $it" },
                entities = listOf(artistSuggestion("Drake", 30_000_000), Suggestion.Song("Drake Song", "X", null, 5000, false)),
            )
        val shown = SuggestionRanker.rank("drak", emptyList(), remote)
        assertNotNull(shown.firstOrNull())
        assertTrue("${shown.size} rows", shown.size <= SuggestionPolicy.budget("drak", false).maxRows)
        assertTrue(SuggestionRanker.rank("drak", emptyList(), remote, submitted = true).isEmpty())
    }

    @Test
    fun aTypedFragmentOffersAMatchingTag() {
        val shown = SuggestionRanker.rank("chil", emptyList(), RemoteSuggestions())
        val tag = shown.filterIsInstance<Suggestion.Tag>().firstOrNull()
        assertNotNull(tag)
        assertEquals("#chill", tag!!.query)
        assertEquals("Vibe", tag.kind)
    }

    @Test
    fun tagsAreCappedAndNeverOfferedForMultiWordText() {
        assertTrue(SuggestionRanker.rank("chill vibes", emptyList(), RemoteSuggestions()).none { it is Suggestion.Tag })
        val shown = SuggestionRanker.rank("ro", emptyList(), RemoteSuggestions())
        assertTrue(shown.filterIsInstance<Suggestion.Tag>().size <= 1)
    }

    @Test
    fun aClearlyBestRowCollapsesThePanelInTheRanker() {
        val remote =
            RemoteSuggestions(
                completions = (1..6).map { "weeknd extra $it" },
                entities = listOf(artistSuggestion("The Weeknd", 45_000_000)),
            )
        val shown = SuggestionRanker.rank("the weeknd", emptyList(), remote)
        assertTrue("${shown.size} rows", shown.size <= 3)
        assertTrue(shown.first() is Suggestion.Artist)
    }

    @Test
    fun applyingAnOperatorPrefixesReplacesAndTogglesIt() {
        assertEquals("artist:weeknd", QueryParser.withOperator("weeknd", "artist:"))
        assertEquals("lyrics:weeknd", QueryParser.withOperator("artist:weeknd", "lyrics"))
        assertEquals("weeknd", QueryParser.withOperator("artist:weeknd", "artist:"))
        assertEquals("album:", QueryParser.withOperator("", "album"))
        assertEquals("title:re: zero", QueryParser.withOperator("re: zero", "title"))
    }

    private fun songSuggestion(title: String) = Suggestion.Song(title, "Someone", null, 5000, false)

    @Test
    fun anOperatorAimsTheSuggestionsAtOneKindOfRow() {
        val remote =
            RemoteSuggestions(
                completions = listOf("weeknd blinding lights"),
                entities = listOf(artistSuggestion("The Weeknd", 45_000_000), songSuggestion("Weekend Vibes")),
            )
        val shown = SuggestionRanker.rank("artist:weeknd", emptyList(), remote)
        assertTrue("was $shown", shown.isNotEmpty() && shown.all { it is Suggestion.Artist })
        assertEquals("weeknd", SuggestionRanker.effectiveText("artist:weeknd"))
        val songs = SuggestionRanker.rank("title:weeke", emptyList(), remote)
        assertTrue("was $songs", songs.isNotEmpty() && songs.all { it is Suggestion.Song })
    }

    @Test
    fun anOperatorWithNothingAfterItOrOneThatHasNoSuggestionsShowsNothing() {
        val remote = RemoteSuggestions(entities = listOf(artistSuggestion("The Weeknd", 45_000_000)))
        assertTrue(SuggestionRanker.rank("artist:", emptyList(), remote).isEmpty())
        assertTrue(SuggestionRanker.rank("lyrics:weeknd", emptyList(), remote).isEmpty())
        assertNull(SuggestionRanker.effectiveText("playlist:chill"))
    }

    @Test
    fun aQueryAlreadyMadeOfSeveralPartsGetsNoSuggestions() {
        val remote = RemoteSuggestions(entities = listOf(artistSuggestion("The Weeknd", 45_000_000)))
        assertTrue(SuggestionRanker.rank("artist:weeknd hurricane", emptyList(), remote).isEmpty())
    }

    @Test
    fun aTwoLetterFragmentDoesNotOfferATagUnlessItIsTheWholeWord() {
        assertTrue(SuggestionRanker.rank("dr", emptyList(), RemoteSuggestions()).none { it is Suggestion.Tag })
        val pop = SuggestionRanker.rank("pop", emptyList(), RemoteSuggestions()).filterIsInstance<Suggestion.Tag>().single()
        assertEquals("#pop", pop.query)
        assertEquals("Type", pop.kind)
    }

    @Test
    fun aTagNeverOutranksAnExactArtist() {
        val remote = RemoteSuggestions(entities = listOf(artistSuggestion("Rock", 20_000_000)))
        val shown = SuggestionRanker.rank("rock", emptyList(), remote)
        assertTrue("was $shown", shown.first() is Suggestion.Artist)
    }

    @Test
    fun aPlaylistIsReadByWhatTheCatalogueReturnedNotWhatWasAskedFor() {
        assertEquals(25, PlaylistQueue.nextIndex(0, 25, knownTotal = 0))
        assertEquals(50, PlaylistQueue.nextIndex(25, 25, knownTotal = 0))
        assertNull(PlaylistQueue.nextIndex(50, 0, knownTotal = 0))
    }

    @Test
    fun aPlaylistStopsAtItsKnownSizeAndAtTheCap() {
        assertNull(PlaylistQueue.nextIndex(0, 100, knownTotal = 100))
        assertEquals(100, PlaylistQueue.nextIndex(0, 100, knownTotal = 250))
        assertNull(PlaylistQueue.nextIndex(1_900, 100, knownTotal = 9_000))
        assertEquals(100, PlaylistQueue.limitFor(0))
        assertEquals(40, PlaylistQueue.limitFor(1_960))
        assertEquals(0, PlaylistQueue.limitFor(2_000))
    }

    @Test
    fun onlyNewSongsAreAppended() {
        val page = listOf(track("A", "x"), track("B", "x"), track("A", "x"), track("C", "x"))
        val fresh = PlaylistQueue.fresh(page, setOf(track("B", "x").isrc))
        assertEquals(listOf("A", "C"), fresh.map { it.title })
    }

    @Test
    fun theRestIsOnlyAppendedWhileTheQueueIsStillThePlaylist() {
        val anchor = setOf("1", "2", "3")
        assertTrue(PlaylistQueue.holds(listOf("3", "9", "1", "2"), anchor))
        assertFalse("replaced queue", PlaylistQueue.holds(listOf("7", "8"), anchor))
        assertFalse("a song removed", PlaylistQueue.holds(listOf("1", "2"), anchor))
        assertFalse(PlaylistQueue.holds(listOf("1"), emptySet()))
    }

    @Test
    fun suggestionEntitiesAreDecoded() {
        assertEquals("\u0628\u0632\u0648", decodeHtmlEntities("&#1576;&#1586;&#1608;"))
        assertEquals("\u0628\u0632\u0648", decodeHtmlEntities("&amp;#1576;&amp;#1586;&amp;#1608;"))
        assertEquals("rock & roll", decodeHtmlEntities("rock &amp; roll"))
        assertEquals("plain", decodeHtmlEntities("plain"))
    }
}
