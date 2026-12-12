package com.gamut.feature.library

internal object LocalTitleCleaner {
    private val leadingTrackNumber = Regex("^\\s*\\d{1,3}\\s*[-.)]?\\s+")
    private val releaseNoiseBracket =
        Regex("\\s*[(\\[](official|lyrics?|video|audio|hd|hq|4k|remaster|visualizer)[^)\\]]*[)\\]]", RegexOption.IGNORE_CASE)
    private val whitespaceRun = Regex("\\s+")

    fun normalize(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    fun clean(raw: String): String =
        raw
            .replace('_', ' ')
            .replace(leadingTrackNumber, "")
            .replace(releaseNoiseBracket, "")
            .replace(whitespaceRun, " ")
            .trim()
}
