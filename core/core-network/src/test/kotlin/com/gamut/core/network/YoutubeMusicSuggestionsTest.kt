package com.gamut.core.network

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeMusicSuggestionsTest {
    private fun col(text: String) =
        """{ "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "$text" } ] } } }"""

    private val sample =
        """
        { "contents": [
          { "searchSuggestionsSectionRenderer": { "contents": [
            { "searchSuggestionRenderer": {
              "suggestion": { "runs": [ { "text": "بزو" }, { "text": "دي" } ] },
              "navigationEndpoint": { "searchEndpoint": { "query": "بزودي" } } } },
            { "searchSuggestionRenderer": {
              "suggestion": { "runs": [ { "text": "radio" }, { "text": "head" } ] } } }
          ] } },
          { "searchSuggestionsSectionRenderer": { "contents": [
            { "musicResponsiveListItemRenderer": {
              "thumbnail": { "musicThumbnailRenderer": { "thumbnail": { "thumbnails": [
                { "url": "https://x/a", "width": 60 }, { "url": "https://x/b", "width": 120 } ] } } },
              "flexColumns": [ ${col("الوليد الهلالي")}, ${col("Artist")} ],
              "navigationEndpoint": { "browseEndpoint": { "browseId": "UC1",
                "browseEndpointContextSupportedConfigs": { "browseEndpointContextMusicConfig": {
                  "pageType": "MUSIC_PAGE_TYPE_ARTIST" } } } } } },
            { "musicResponsiveListItemRenderer": {
              "flexColumns": [ ${col("بزودي")}, { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [
                { "text": "Song" }, { "text": " • " }, { "text": "Al Walid Hallani" }, { "text": " • " }, { "text": "1M plays" } ] } } } ],
              "navigationEndpoint": { "watchEndpoint": { "videoId": "abc" } } } },
            { "musicResponsiveListItemRenderer": {
              "flexColumns": [ ${col("Clip")}, ${col("Video • Someone • 2M views")} ],
              "navigationEndpoint": { "watchEndpoint": { "videoId": "dQw4w9WgXcQ",
                "watchEndpointMusicSupportedConfigs": { "watchEndpointMusicConfig": {
                  "musicVideoType": "MUSIC_VIDEO_TYPE_OMV" } } } } } },
            { "musicResponsiveListItemRenderer": {
              "flexColumns": [ ${col("بزودي")}, ${col("Album • Al Walid Hallani • 2024")} ],
              "navigationEndpoint": { "browseEndpoint": { "browseId": "MPRE1",
                "browseEndpointContextSupportedConfigs": { "browseEndpointContextMusicConfig": {
                  "pageType": "MUSIC_PAGE_TYPE_ALBUM" } } } } } }
          ] } }
        ] }
        """.trimIndent()

    @Test
    fun parsesCompletionsPreferringTheSearchEndpointQuery() {
        val r = YoutubeMusicSuggestions.parse(Json.parseToJsonElement(sample))
        assertEquals(listOf("بزودي", "radiohead"), r.completions)
    }

    @Test
    fun parsesArtistSongAlbumAndVideoCards() {
        val r = YoutubeMusicSuggestions.parse(Json.parseToJsonElement(sample))
        assertEquals("الوليد الهلالي", r.artists.single().name)
        assertEquals("https://x/b", r.artists.single().imageUrl)
        assertEquals("بزودي", r.songs.single().title)
        assertEquals("Al Walid Hallani", r.songs.single().artist)
        assertEquals("Al Walid Hallani", r.albums.single().artist)
        assertTrue(r.songs.none { it.title == "Clip" })
        val video = r.videos.single()
        assertEquals("dQw4w9WgXcQ", video.videoId)
        assertEquals("Someone", video.artist)
        assertEquals("2M views", video.plays)
    }
}
