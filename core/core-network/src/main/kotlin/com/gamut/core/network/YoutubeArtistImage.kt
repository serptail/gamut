package com.gamut.core.network

private val SizedSuffix = Regex("=w\\d+-h\\d+[^/?#]*$")
private val SquareSuffix = Regex("=s\\d+[^/?#]*$")

fun upscaledYoutubeArtistImage(
    url: String,
    size: Int = 800,
): String {
    if (!url.contains("googleusercontent.com") && !url.contains("ggpht.com")) return url
    return when {
        SizedSuffix.containsMatchIn(url) -> SizedSuffix.replace(url, "=w$size-h$size-l90-rj")
        SquareSuffix.containsMatchIn(url) -> SquareSuffix.replace(url, "=s$size-c-k-c0x00ffffff-no-rj")
        else -> url
    }
}
