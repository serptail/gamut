package com.gamut.core.cast

import android.net.Uri
import java.util.Locale

internal fun audioMimeFor(extension: String): String? =
    when (extension.trim().lowercase(Locale.US)) {
        "m4a", "m4b", "mp4" -> "audio/mp4"
        "aac" -> "audio/aac"
        "mp3" -> "audio/mpeg"
        "flac" -> "audio/flac"
        "wav" -> "audio/wav"
        "ogg", "oga", "opus" -> "audio/ogg"
        "webm", "weba" -> "audio/webm"
        else -> null
    }

internal fun streamContentType(url: String): String {
    val uri = Uri.parse(url)
    uri.getQueryParameter("mime")?.takeIf { it.startsWith("audio/") }?.let { return it }
    val extension = uri.lastPathSegment?.substringAfterLast('.', "").orEmpty()
    return audioMimeFor(extension) ?: "audio/mp4"
}
