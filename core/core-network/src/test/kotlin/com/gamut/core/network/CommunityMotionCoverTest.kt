package com.gamut.core.network

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommunityMotionCoverTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun entry(
        song: String,
        artist: String = "The Weeknd",
        album: String = "",
        url: String = "https://clips.example/${song.lowercase().replace(' ', '-')}.mp4",
    ) = CommunityEntry(song, artist, album, url)

    private fun pick(
        entries: List<CommunityEntry>,
        title: String,
        artist: String = "The Weeknd",
        album: String? = null,
    ) = pickCommunityEntry(entries, title, artist, album)?.song

    @Test fun `lines parse and a bad line costs only itself`() {
        val root =
            json.parseToJsonElement(
                """{"items":[
                    {"song":"Starboy","artist":"The Weeknd","album":"Starboy","url":"https://clips.example/a.mp4"},
                    {"song":"No Artist","url":"https://clips.example/b.mp4"},
                    {"song":"Plain Http","artist":"X","url":"http://clips.example/c.mp4"},
                    {"song":"No Url","artist":"X"},
                    {"song":"  ","artist":"X","url":"https://clips.example/d.mp4"},
                    "not an object",
                    {"song":"Blinding Lights","artist":"The Weeknd","url":"https://clips.example/e.m3u8"}
                ]}""",
            )
        val parsed = parseCommunityIndex(root)
        assertEquals(listOf("Starboy", "Blinding Lights"), parsed.map { it.song })
        assertEquals("", parsed[1].album)
    }

    @Test fun `a document that is not an index is empty, not an error`() {
        assertEquals(emptyList<CommunityEntry>(), parseCommunityIndex(null))
        assertEquals(emptyList<CommunityEntry>(), parseCommunityIndex(json.parseToJsonElement("[]")))
        assertEquals(emptyList<CommunityEntry>(), parseCommunityIndex(json.parseToJsonElement("""{"items":"nope"}""")))
    }

    @Test fun `the same song by the same artist is found`() {
        assertEquals("Starboy", pick(listOf(entry("Starboy")), "Starboy"))
    }

    @Test fun `a featured credit on the track still finds the song`() {
        assertEquals("Starboy", pick(listOf(entry("Starboy")), "Starboy (feat. Daft Punk)"))
    }

    @Test fun `another artist's song of the same name is not a match`() {
        assertNull(pick(listOf(entry("Starboy", artist = "Someone Else")), "Starboy"))
    }

    @Test fun `an identical title beats one that merely contains it`() {
        val entries = listOf(entry("Starboy Reprise"), entry("Starboy"))
        assertEquals("Starboy", pick(entries, "Starboy"))
    }

    @Test fun `a contained title is accepted when nothing better exists`() {
        assertEquals("Starboy Reprise", pick(listOf(entry("Starboy Reprise")), "Starboy"))
    }

    @Test fun `short titles are not matched by containment`() {
        assertNull(pick(listOf(entry("Go Away")), "Go"))
    }

    @Test fun `a contained title has to be whole words`() {
        assertNull(pick(listOf(entry("Gloves Off")), "Love Off"))
    }

    @Test fun `a remix is not the original`() {
        assertNull(pick(listOf(entry("Starboy (Remix)")), "Starboy"))
        assertNull(pick(listOf(entry("Starboy")), "Starboy (Live)"))
    }

    @Test fun `the same release beats an unknown one`() {
        val entries = listOf(entry("Starboy", album = "", url = "https://clips.example/unknown.mp4"), entry("Starboy", album = "Starboy"))
        assertEquals("https://clips.example/starboy.mp4", pickCommunityEntry(entries, "Starboy", "The Weeknd", "Starboy")?.url)
    }

    @Test fun `a different release is dropped when both sides name one`() {
        assertNull(pick(listOf(entry("Starboy", album = "Some Other Album")), "Starboy", album = "Starboy"))
    }

    @Test fun `a single's suffix does not make the release differ`() {
        assertEquals("Starboy", pick(listOf(entry("Starboy", album = "Starboy - Single")), "Starboy", album = "Starboy"))
    }

    @Test fun `a clip filed under the same release backs a track the index has no line for`() {
        val entries = listOf(entry("Sidewalks", album = "Starboy"))
        assertEquals("Sidewalks", pick(entries, "Reminder", album = "Starboy"))
    }

    @Test fun `the release fallback needs the same release name and artist`() {
        val entries = listOf(entry("Sidewalks", album = "Starboy (Deluxe)"), entry("Sidewalks", artist = "Someone Else", album = "Starboy"))
        assertNull(pick(entries, "Reminder", album = "Starboy"))
    }

    @Test fun `without a release there is no release fallback`() {
        assertNull(pick(listOf(entry("Sidewalks", album = "Starboy")), "Reminder"))
    }
}
