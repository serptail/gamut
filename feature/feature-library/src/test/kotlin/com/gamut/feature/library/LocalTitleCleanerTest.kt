package com.gamut.feature.library

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalTitleCleanerTest {
    private fun clean(s: String) = LocalTitleCleaner.clean(s)

    @Test
    fun aLeadingTrackNumberIsRemoved() {
        assertEquals("Blinding Lights", clean("01 - Blinding Lights"))
        assertEquals("Blinding Lights", clean("05. Blinding Lights"))
        assertEquals("Blinding Lights", clean("12) Blinding Lights"))
    }

    @Test
    fun underscoresBecomeSpaces() {
        assertEquals("Blinding Lights", clean("Blinding_Lights"))
    }

    @Test
    fun releaseNoiseInBracketsIsStripped() {
        assertEquals("Song Name", clean("Song Name (Official Video)"))
        assertEquals("Song Name", clean("Song_Name_[Lyrics]"))
        assertEquals("Song Name", clean("Song Name (Official Music Video) [HD]"))
        assertEquals("Song Name", clean("Song Name (REMASTERED 2011)"))
    }

    @Test
    fun theNoiseMatchIsCaseInsensitive() {
        assertEquals("Song Name", clean("Song Name (OFFICIAL AUDIO)"))
    }

    @Test
    fun meaningfulBracketsAreKept() {
        assertEquals("Song Name (feat. Someone)", clean("Song Name (feat. Someone)"))
        assertEquals("Song Name (Live)", clean("Song Name (Live)"))
    }

    @Test
    fun aTitleThatIsJustANumberIsNotEaten() {
        assertEquals("1999", clean("1999"))
        assertEquals("2112", clean("2112"))
    }

    @Test
    fun whitespaceIsCollapsedAndTrimmed() {
        assertEquals("spaced out", clean("   spaced     out  "))
    }

    @Test
    fun aBlankTitleStaysBlankInsteadOfFailing() {
        assertEquals("", clean(""))
        assertEquals("", clean("   "))
        assertEquals("", clean("(Official Video)"))
    }

    @Test
    fun normalizeKeepsOnlyLettersAndDigits() {
        assertEquals("dontstopbelievin", LocalTitleCleaner.normalize("Don't Stop Believin'!"))
        assertEquals("beyonc\u00E9", LocalTitleCleaner.normalize("Beyonc\u00E9"))
        assertEquals("", LocalTitleCleaner.normalize(" - ! "))
    }
}
