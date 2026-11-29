package com.gamut.core.network

import org.junit.Assert.assertEquals
import org.junit.Test

class YoutubeArtistImageTest {
    @Test
    fun `asks for a larger size when the url carries a width and height request`() {
        assertEquals(
            "https://lh3.googleusercontent.com/abc123=w800-h800-l90-rj",
            upscaledYoutubeArtistImage("https://lh3.googleusercontent.com/abc123=w226-h226-l90-rj"),
        )
    }

    @Test
    fun `asks for a larger size when the url carries a square size request`() {
        assertEquals(
            "https://yt3.googleusercontent.com/abc123=s800-c-k-c0x00ffffff-no-rj",
            upscaledYoutubeArtistImage("https://yt3.googleusercontent.com/abc123=s88-c-k-c0x00ffffff-no-rj"),
        )
    }

    @Test
    fun `honours the requested size`() {
        assertEquals(
            "https://lh3.googleusercontent.com/abc123=w400-h400-l90-rj",
            upscaledYoutubeArtistImage("https://lh3.googleusercontent.com/abc123=w60-h60-p-l90-rj", size = 400),
        )
    }

    @Test
    fun `leaves a google url without a size request unchanged`() {
        val url = "https://lh3.googleusercontent.com/abc123"
        assertEquals(url, upscaledYoutubeArtistImage(url))
    }

    @Test
    fun `leaves other hosts unchanged even when they look sized`() {
        val url = "https://example.com/photo=w226-h226-l90-rj"
        assertEquals(url, upscaledYoutubeArtistImage(url))
    }
}
