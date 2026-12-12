package com.gamut.core.network

import com.gamut.core.model.Track
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class AppleMotionCoverTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun album(
        name: String,
        artist: String,
    ) = AmpAlbum(id = "1", name = name, artist = artist, motionUrl = null)

    private fun track(
        title: String,
        artist: String,
    ) = Track(isrc = "x", title = title, artist = artist, durationMs = 1_000L)

    @Test fun `same album and artist match`() {
        assertTrue(albumMatches("Blonde", "Frank Ocean", album("Blonde", "Frank Ocean")))
    }

    @Test fun `apple single and ep suffixes are ignored`() {
        assertTrue(albumMatches("Espresso", "Sabrina Carpenter", album("Espresso - Single", "Sabrina Carpenter")))
        assertTrue(albumMatches("Short n' Sweet", "Sabrina Carpenter", album("Short n' Sweet - EP", "Sabrina Carpenter")))
    }

    @Test fun `featured artists on the track do not break the match`() {
        assertTrue(albumMatches("Utopia", "Travis Scott feat. Drake", album("Utopia", "Travis Scott")))
    }

    @Test fun `edition suffixes still match`() {
        assertTrue(albumMatches("Midnights", "Taylor Swift", album("Midnights (3am Edition)", "Taylor Swift")))
    }

    @Test fun `a different album or artist is rejected`() {
        assertFalse(albumMatches("Blonde", "Frank Ocean", album("Channel Orange", "Frank Ocean")))
        assertFalse(albumMatches("Blonde", "Frank Ocean", album("Blonde", "Some Cover Band")))
    }

    @Test fun `a missing or one letter album name is rejected`() {
        assertFalse(albumMatches(null, "Frank Ocean", album("Blonde", "Frank Ocean")))
        assertFalse(albumMatches("X", "Ed Sheeran", album("X", "Ed Sheeran")))
    }

    @Test fun `song matching needs title and artist`() {
        assertTrue(songMatches(track("Nights", "Frank Ocean"), AmpSong("Nights", "Frank Ocean", "9")))
        assertFalse(songMatches(track("Nights", "Frank Ocean"), AmpSong("Ivy", "Frank Ocean", "9")))
    }

    private fun b64(text: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray())

    private fun jwt(payload: String) = "eyJhbGciOiJFUzI1NiJ9.${b64(payload)}.c2ln"

    private val decode: (String) -> String = { segment -> String(Base64.getUrlDecoder().decode(segment)) }

    @Test fun `a valid web player token is found in surrounding text`() {
        val token = jwt("""{"iss":"AMPWebPlay","exp":2000000000}""")
        val found = findAmpToken("var t=\"$token\";", nowEpochSeconds = 1_000L, rejected = null, json = json, decodeBase64Url = decode)
        assertEquals(token, found?.value)
        assertEquals(2_000_000_000L, found?.expiresAtEpochSeconds)
    }

    @Test fun `expired, foreign and rejected tokens are skipped`() {
        val expired = jwt("""{"iss":"AMPWebPlay","exp":1200}""")
        val foreign = jwt("""{"iss":"SomeoneElse","exp":2000000000}""")
        val good = jwt("""{"iss":"AMPWebPlay","exp":2000000000}""")
        assertNull(findAmpToken(expired, 1_000L, null, json, decode))
        assertNull(findAmpToken(foreign, 1_000L, null, json, decode))
        assertNull(findAmpToken(good, 1_000L, rejected = good, json = json, decodeBase64Url = decode))
    }

    private fun obj(text: String) = json.parseToJsonElement(text).jsonObject

    @Test fun `the square loop is preferred over the tall one`() {
        val ev =
            obj(
                """{"motionDetailTall":{"video":"https://x/tall.m3u8"},"motionDetailSquare":{"video":"https://x/square.m3u8"}}""",
            )
        assertEquals("https://x/square.m3u8", pickMotionUrl(ev))
    }

    @Test fun `a tall loop is used when there is no square one`() {
        assertEquals("https://x/tall.m3u8", pickMotionUrl(obj("""{"motionDetailTall":{"video":"https://x/tall.m3u8"}}""")))
    }

    @Test fun `an unknown square key is still found`() {
        assertEquals("https://x/s.m3u8", pickMotionUrl(obj("""{"motionSquareFuture":{"video":"https://x/s.m3u8"}}""")))
    }

    @Test fun `no video or a non https url yields nothing`() {
        assertNull(pickMotionUrl(null))
        assertNull(pickMotionUrl(obj("""{"motionDetailSquare":{"video":"http://x/insecure.m3u8"}}""")))
        assertNull(pickMotionUrl(obj("""{"other":{}}""")))
    }

    @Test fun `the tall loop is picked on its own and square ignored`() {
        val ev =
            obj(
                """{"motionDetailSquare":{"video":"https://x/square.m3u8"},"motionDetailTall":{"video":"https://x/tall.m3u8"}}""",
            )
        assertEquals("https://x/tall.m3u8", pickTallMotionUrl(ev))
        assertEquals("https://x/square.m3u8", pickMotionUrl(ev))
    }

    @Test fun `no tall loop yields nothing and an unknown tall key is still found`() {
        assertNull(pickTallMotionUrl(null))
        assertNull(pickTallMotionUrl(obj("""{"motionDetailSquare":{"video":"https://x/square.m3u8"}}""")))
        assertEquals("https://x/t.m3u8", pickTallMotionUrl(obj("""{"motionTallFuture":{"video":"https://x/t.m3u8"}}""")))
    }

    @Test fun `an album carries both loops and the banner prefers the tall one`() {
        val root =
            json.parseToJsonElement(
                """{"data":[{"id":"7","attributes":{"name":"A","artistName":"B","editorialVideo":
                {"motionDetailSquare":{"video":"https://x/s.m3u8"},"motionDetailTall":{"video":"https://x/t.m3u8"}}}}]}""",
            )
        val cover = parseAlbums(root).single().toMotionCover()!!
        assertEquals("https://x/s.m3u8", cover.urlFor(preferTall = false))
        assertEquals("https://x/t.m3u8", cover.urlFor(preferTall = true))
    }

    @Test fun `a square only album uses the square loop for banners too`() {
        val cover = com.gamut.core.model.MotionCover(videoUrl = "https://x/s.m3u8")
        assertEquals("https://x/s.m3u8", cover.urlFor(preferTall = true))
    }

    @Test fun `search albums parse with their video`() {
        val root =
            json.parseToJsonElement(
                """{"results":{"albums":{"data":[{"id":"42","attributes":{"name":"Blonde","artistName":"Frank Ocean",
                "editorialVideo":{"motionDetailSquare":{"video":"https://x/b.m3u8"}}}}]}}}""",
            )
        val parsed = parseSearchAlbums(root)
        assertEquals(1, parsed.size)
        assertEquals("42", parsed[0].id)
        assertEquals("https://x/b.m3u8", parsed[0].motionUrl)
    }
}
