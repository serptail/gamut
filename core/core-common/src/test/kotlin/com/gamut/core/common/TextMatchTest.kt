package com.gamut.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextMatchTest {
    @Test
    fun normalizesAccentsAndReleaseNoise() {
        assertEquals("beyonce halo", TextMatch.norm("Beyonce - Halo (Official Video)"))
    }

    @Test
    fun extractsPrimaryArtistBeforeFeatureCredit() {
        assertEquals("taylor swift", TextMatch.primaryArtist("Taylor Swift feat. Ed Sheeran"))
    }

    @Test
    fun identifiesDerivativeTerms() {
        assertTrue("remix" in TextMatch.toks("Love Story (Taylor's Version) Remix"))
    }

    @Test
    fun keepsNonLatinLettersInsteadOfDroppingThem() {
        assertEquals("монеточка раз два", TextMatch.norm("Монеточка - Раз, два!"))
        assertTrue(TextMatch.toks("Монеточка").isNotEmpty())
        assertTrue(TextMatch.toks("夜に駆ける").isNotEmpty())
    }

    @Test
    fun dropsOptionalAccentsOnlyInScriptsThatTreatThemAsOptional() {
        assertEquals("beyonce", TextMatch.norm("Beyoncé"))
        assertEquals(TextMatch.norm("Елка"), TextMatch.norm("Ёлка"))
        assertEquals(TextMatch.norm("ΜΟΝΟ"), TextMatch.norm("Μόνο"))
        assertEquals("محمد", TextMatch.norm("مُحَمَّد"))
        assertEquals(TextMatch.norm("احمد"), TextMatch.norm("أحمد"))
    }

    @Test
    fun keepsCombiningMarksThatAreAPartOfTheLetter() {
        assertEquals("किताब", TextMatch.norm("किताब"))
        assertEquals(setOf("किताब"), TextMatch.toks("किताब"))
        assertEquals("が", TextMatch.norm("が"))
        assertEquals("한국어 노래", TextMatch.norm("한국어 노래"))
    }

    @Test
    fun splitsScriptsWrittenWithoutSpacesIntoCharacterPairs() {
        assertEquals(setOf("告白", "白气", "气球"), TextMatch.toks("告白气球"))
        assertEquals(setOf("米"), TextMatch.toks("米"))
        assertTrue(TextMatch.toks("周杰伦告白气球MV").containsAll(TextMatch.toks("告白气球")))
        assertTrue(TextMatch.toks("YOASOBI夜に駆ける").containsAll(setOf("yoasobi", "夜に", "駆け", "ける")))
    }

    @Test
    fun foldsFullWidthFormsAndJoiners() {
        assertEquals("abc 123", TextMatch.norm("ＡＢＣ\u3000１２３"))
        assertEquals("میروم", TextMatch.norm("می\u200Cروم"))
    }

    @Test
    fun splitsArtistListsOnNonLatinSeparators() {
        assertEquals("米津玄師", TextMatch.primaryArtist("米津玄師、菅田将暉"))
        assertEquals(TextMatch.norm("أحمد"), TextMatch.primaryArtist("أحمد، محمد"))
    }

    @Test
    fun foldKeepsBracketedTextThatNormDrops() {
        assertEquals("song live", TextMatch.fold("Song (Live)"))
        assertEquals("song", TextMatch.norm("Song [Live]"))
    }

    @Test
    fun romanizesCyrillicGreekAndHangulWithoutAnySystemLibrary() {
        assertEquals("monetochka", TextMatch.romanize("Монеточка"))
        assertEquals("shchuka zhizn", TextMatch.romanize("Щука Жизнь"))
        assertEquals("mono", TextMatch.romanize("Μόνο"))
        assertEquals("bangtansonyeondan", TextMatch.romanize("방탄소년단"))
        assertEquals("bomnal", TextMatch.romanize("봄날"))
        assertEquals("beyonce halo", TextMatch.romanize("Beyoncé - Halo"))
        assertEquals(setOf("monetochka", "kazhdyi", "raz"), TextMatch.romanToks("Монеточка - Каждый раз"))
    }

    @Test
    fun knowsWhichTextIsAlreadyLatin() {
        assertTrue(TextMatch.isLatinText("Beyoncé"))
        assertTrue(TextMatch.isLatinText("AC/DC 90"))
        assertFalse(TextMatch.isLatinText("Монеточка"))
        assertFalse(TextMatch.isLatinText("周杰倫 Jay"))
    }

    @Test
    fun looseMatchingToleratesSmallSpellingDifferencesInLongWordsOnly() {
        assertTrue(TextMatch.looseContains(setOf("chaikovsky"), "chaikovskii"))
        assertTrue(TextMatch.looseContains(setOf("monetochka"), "monetochka"))
        assertFalse(TextMatch.looseContains(setOf("cat"), "cut"))
        assertFalse(TextMatch.looseContains(setOf("monetochka"), "metallica"))
    }

    @Test
    fun coreTitleDropsReleaseDecorationsButKeepsWhatChangesTheRecording() {
        assertEquals("Blinding Lights", TextMatch.coreTitle("Blinding Lights - Remastered 2011"))
        assertEquals("Song", TextMatch.coreTitle("Song (feat. Drake)"))
        assertEquals("Song", TextMatch.coreTitle("Song feat. Drake"))
        assertEquals("Song", TextMatch.coreTitle("Song (Single Version)"))
        assertEquals("Song", TextMatch.coreTitle("Song - Radio Edit"))
        assertEquals("Song", TextMatch.coreTitle("Song (From \"The Movie\")"))
        assertEquals("Love Story (Taylor's Version)", TextMatch.coreTitle("Love Story (Taylor's Version)"))
        assertEquals("Song (Live)", TextMatch.coreTitle("Song (Live)"))
        assertEquals("Song - Live at Wembley", TextMatch.coreTitle("Song - Live at Wembley"))
        assertEquals("Song (Remix)", TextMatch.coreTitle("Song (Remix)"))
        assertEquals("Hey - Jude", TextMatch.coreTitle("Hey - Jude"))
        assertEquals("(Remastered)", TextMatch.coreTitle("(Remastered)"))
    }
}
