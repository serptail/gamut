package com.gamut.feature.search

import com.gamut.core.common.TrackIdentity

/**
 * Decides whether two catalog entries are the same album. Used to pick another edition of an album in the Apple
 * catalog and to accept (or reject) a YouTube Music album, so it errs on the side of rejecting: showing the wrong
 * album's songs under the right cover is worse than showing nothing.
 */
internal object AlbumMatch {
    private val EDITION_BRACKETS =
        Regex(
            """\s*[(\[][^)\]]*\b(deluxe|expanded|remaster(ed)?|bonus|anniversary|special|collector|platinum|explicit|clean|edition|version|reissue|tour)\b[^)\]]*[)\]]""",
            RegexOption.IGNORE_CASE,
        )
    private val RELEASE_TYPE_SUFFIX = Regex("""\s+-\s+(single|ep)\s*$""", RegexOption.IGNORE_CASE)
    private val YEAR = Regex("""^\d{4}$""")

    /** The album title with edition decorations removed, e.g. "Album (Deluxe Edition)" and "Album - EP" both become "album". */
    fun key(title: String): String {
        val stripped = title.replace(EDITION_BRACKETS, "").replace(RELEASE_TYPE_SUFFIX, "")
        return TrackIdentity.fold(stripped).ifBlank { TrackIdentity.fold(title) }
    }

    fun sameAlbum(
        a: String,
        b: String,
    ): Boolean {
        val ka = key(a)
        return ka.isNotBlank() && ka == key(b)
    }

    fun sameArtist(
        a: String,
        b: String,
    ): Boolean {
        val fa = TrackIdentity.fold(a)
        val fb = TrackIdentity.fold(b)
        return fa.isNotBlank() && fb.isNotBlank() && (fa.contains(fb) || fb.contains(fa))
    }

    /** Artist-page album cards carry the release year in the subtitle, which is not an artist name. */
    fun isYear(value: String): Boolean = YEAR.matches(value.trim())
}
