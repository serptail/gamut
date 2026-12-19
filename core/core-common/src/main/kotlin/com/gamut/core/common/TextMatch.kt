package com.gamut.core.common

import java.lang.Character.UnicodeScript
import java.text.Normalizer

object TextMatch {
    private val NOISE =
        Regex(
            """\((official|lyrics?|audio|video|visualizer|hd|hq)[^)]*\)|\[[^]]*]|official (music )?video""",
            RegexOption.IGNORE_CASE,
        )
    val DERIVATIVE =
        setOf(
            "remix",
            "cover",
            "karaoke",
            "instrumental",
            "slowed",
            "sped",
            "reverb",
            "nightcore",
            "8d",
            "tribute",
            "live",
            "lullaby",
            "mashup",
            "acoustic",
            "made",
            "famous",
            "originally",
            "performed",
            "style",
            // The same markers in other scripts. Unspaced scripts (Chinese, Japanese, Thai) are matched
            // as character pairs, so only two-character terms can appear here.
            "ремикс",
            "кавер",
            "караоке",
            "инструментал",
            "ريمكس",
            "كاريوكي",
            "리믹스",
            "커버",
            "노래방",
            "翻唱",
        )

    // Accents and vowel points are optional in everyday writing for these scripts (cafe/café, ё/е, Μόνο/ΜΟΝΟ,
    // مُحَمَّد/محمد), so they are dropped for matching. Every other script keeps its combining marks: in Hindi,
    // Thai or Japanese they are part of the letter and removing them changes the word.
    private val OPTIONAL_MARK_SCRIPTS =
        setOf(
            UnicodeScript.LATIN,
            UnicodeScript.CYRILLIC,
            UnicodeScript.GREEK,
            UnicodeScript.ARABIC,
            UnicodeScript.HEBREW,
        )

    // Scripts written without spaces between words. A whole title is one "word" there, so it is matched as
    // overlapping character pairs instead.
    private val UNSPACED_SCRIPTS =
        setOf(
            UnicodeScript.HAN,
            UnicodeScript.HIRAGANA,
            UnicodeScript.KATAKANA,
            UnicodeScript.THAI,
            UnicodeScript.LAO,
            UnicodeScript.KHMER,
            UnicodeScript.MYANMAR,
        )

    private val NOT_TEXT = Regex("[^\\p{L}\\p{M}\\p{N} ]")
    private val SPACES = Regex(" +")
    private val ARTIST_SEPARATOR = Regex("\\s+(feat\\.?|ft\\.?|featuring|&|x)\\s+|,|\u3001|\uFF0C|\u060C", RegexOption.IGNORE_CASE)

    /**
     * Lowercased text with optional accents removed and every run of anything that is not a letter or digit
     * (in any script) collapsed to one space. Unlike [norm] it keeps bracketed text such as "(Live)".
     */
    fun fold(value: String): String = squash(strip(value))

    fun norm(value: String): String = squash(strip(value).replace(NOISE, " "))

    fun toks(value: String): Set<String> {
        val out = LinkedHashSet<String>()
        for (word in norm(value).split(' ')) {
            if (word.isNotEmpty()) addWord(word, out)
        }
        return out
    }

    fun primaryArtist(value: String): String = norm(value.split(ARTIST_SEPARATOR).first())

    // ---- Matching across scripts ("Монеточка" on the song, "MONETOCHKA" on the YouTube channel) ----

    /** True when the text has no letters outside the Latin range, so romanizing it would change nothing. */
    fun isLatinText(value: String): Boolean = value.none { it.code > 0x24F && it.isLetter() }

    /** The text written in Latin letters, lowercased and cleaned like [norm]. Latin text comes back unchanged. */
    fun romanize(value: String): String = transliterate(norm(value))

    /** Like [toks], but for the romanized text. Compare these with [looseContains] because spellings differ a little. */
    fun romanToks(value: String): Set<String> {
        val out = LinkedHashSet<String>()
        for (word in romanize(value).split(' ')) {
            if (word.isNotEmpty()) addWord(word, out)
        }
        return out
    }

    /** True when [token] is in [tokens], or is within one or two letters of a long token in it ("chaikovskii" ~ "chaikovsky"). */
    fun looseContains(
        tokens: Set<String>,
        token: String,
    ): Boolean {
        if (token in tokens) return true
        if (token.length < 5) return false
        val allowed = if (token.length >= 8) 2 else 1
        return tokens.any { other ->
            other.length >= 5 && kotlin.math.abs(other.length - token.length) <= allowed && editDistance(other, token) <= allowed
        }
    }

    // Words that only describe a release ("Remastered 2011", "Single Version", "Radio Edit"). Words that would change the
    // recording ("Live", "Acoustic", "Remix", "Taylor's Version") are deliberately not here.
    private val DECORATION_WORDS =
        setOf(
            "remaster", "remastered", "remastering", "mono", "stereo", "single", "album", "radio", "edit", "original", "version",
            "explicit", "clean", "deluxe", "bonus", "track", "anniversary", "expanded", "edition", "mix", "digital", "the", "a",
            "hd", "hq", "audio", "official",
        )
    private val DECORATION_LEAD = setOf("feat", "ft", "featuring", "with", "from", "prod")
    private const val OPENING_BRACKETS = "(\\[{\uFF08\u3010\u300C\u300E\u300A\u3008"
    private const val CLOSING_BRACKETS = ")\\]}\uFF09\u3011\u300D\u300F\u300B\u3009"
    private val BRACKET_GROUP = Regex("[$OPENING_BRACKETS][^$CLOSING_BRACKETS]*[$CLOSING_BRACKETS]")
    private val DASH_SUFFIX = Regex("^(.*\\S)\\s+[-\u2013\u2014]\\s+([^-\u2013\u2014]*)$")
    private val TRAILING_FEAT = Regex("\\s+(feat\\.?|ft\\.?|featuring)\\s+.+$", RegexOption.IGNORE_CASE)

    private fun isDecoration(text: String): Boolean {
        val words = fold(text).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return false
        if (words.first() in DECORATION_LEAD) return true
        return words.all { it in DECORATION_WORDS || (it.length == 4 && it.all(Char::isDigit)) }
    }

    /**
     * The song's title without release decorations: "Song (feat. X)", "Song - Remastered 2011", "Song (Single Version)"
     * all become "Song". Brackets and suffixes that change the recording ("Live", "Remix", "Taylor's Version") stay.
     */
    fun coreTitle(value: String): String {
        var text = BRACKET_GROUP.replace(value) { if (isDecoration(it.value)) " " else it.value }
        DASH_SUFFIX.find(text)?.let { if (isDecoration(it.groupValues[2])) text = it.groupValues[1] }
        text = TRAILING_FEAT.replace(text, "")
        text = text.replace(SPACES, " ").trim()
        return if (fold(text).isEmpty()) value else text
    }

    private fun editDistance(
        a: String,
        b: String,
    ): Int {
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in a.indices) {
            current[0] = i + 1
            for (j in b.indices) {
                current[j + 1] = minOf(current[j] + 1, previous[j + 1] + 1, previous[j] + if (a[i] == b[j]) 0 else 1)
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous[b.length]
    }

    private fun transliterate(text: String): String {
        if (isLatinText(text)) return text
        val out = StringBuilder(text.length + 8)
        val pending = StringBuilder()

        fun flush() {
            if (pending.isEmpty()) return
            out.append(' ').append(viaIcu(pending.toString())).append(' ')
            pending.setLength(0)
        }

        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            val mapped = tableLookup(cp)
            when {
                mapped != null -> {
                    flush()
                    out.append(mapped)
                }
                isMark(cp) && pending.isNotEmpty() -> pending.appendCodePoint(cp)
                cp < 0x250 || !Character.isLetter(cp) -> {
                    flush()
                    out.appendCodePoint(cp)
                }
                else -> pending.appendCodePoint(cp)
            }
        }
        flush()
        return squash(out.toString())
    }

    private fun tableLookup(cp: Int): String? =
        when {
            cp in 0x0400..0x052F -> CYRILLIC[cp.toChar()]
            cp in 0x0370..0x03FF -> GREEK[cp.toChar()]
            cp in 0xAC00..0xD7A3 -> hangul(cp)
            else -> null
        }

    private fun hangul(cp: Int): String {
        val index = cp - 0xAC00
        return HANGUL_LEAD[index / 588] + HANGUL_VOWEL[(index % 588) / 28] + HANGUL_TAIL[index % 28]
    }

    private fun table(spec: String): Map<Char, String> =
        buildMap {
            spec.split(' ').chunked(2).forEach { (letter, latin) -> put(letter[0], if (latin == "-") "" else latin) }
        }

    private val CYRILLIC =
        table(
            "а a б b в v г g д d е e ё e ж zh з z и i й y к k л l м m н n о o п p р r с s т t у u ф f х kh ц ts ч ch ш sh " +
                "щ shch ъ - ы y ь - э e ю yu я ya і i ї yi є ye ґ g ј j љ lj њ nj ћ c ђ dj џ dz ў u",
        )
    private val GREEK =
        table(
            "α a β v γ g δ d ε e ζ z η i θ th ι i κ k λ l μ m ν n ξ x ο o π p ρ r σ s ς s τ t υ y φ f χ ch ψ ps ω o",
        )
    private val HANGUL_LEAD = "g kk n d tt r m b pp s ss - j jj ch k t p h".split(' ').map { if (it == "-") "" else it }
    private val HANGUL_VOWEL = "a ae ya yae eo e yeo ye o wa wae oe yo u wo we wi yu eu ui i".split(' ')
    private val HANGUL_TAIL =
        "- g kk gs n nj nh d l lg lm lb ls lt lp lh m b bs s ss ng j ch k t p h".split(' ').map { if (it == "-") "" else it }

    // Chinese characters, kana, Arabic, Hebrew, Indic scripts, Thai and the rest go through the system's ICU
    // transliterator (Android 7+), which has rules for all of them. Without it the text is simply left as it was.
    private val icuTransliterator: Pair<Any, java.lang.reflect.Method>? by lazy {
        try {
            val type = Class.forName("android.icu.text.Transliterator")
            val instance = type.getMethod("getInstance", String::class.java).invoke(null, "Any-Latin; Latin-ASCII")
            instance?.let { it to type.getMethod("transliterate", String::class.java) }
        } catch (_: Throwable) {
            null
        }
    }

    private fun viaIcu(text: String): String {
        val icu = icuTransliterator ?: return text
        return try {
            (icu.second.invoke(icu.first, text) as? String)?.lowercase() ?: text
        } catch (_: Throwable) {
            text
        }
    }

    private fun squash(text: String): String = text.replace(NOT_TEXT, " ").replace(SPACES, " ").trim()

    private fun isMark(codePoint: Int): Boolean =
        when (Character.getType(codePoint)) {
            Character.NON_SPACING_MARK.toInt(),
            Character.COMBINING_SPACING_MARK.toInt(),
            Character.ENCLOSING_MARK.toInt(),
            -> true
            else -> false
        }

    private fun strip(value: String): String {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
        val out = StringBuilder(decomposed.length)
        var baseScript: UnicodeScript? = null
        var i = 0
        while (i < decomposed.length) {
            var cp = decomposed.codePointAt(i)
            i += Character.charCount(cp)
            if (isMark(cp)) {
                if (baseScript in OPTIONAL_MARK_SCRIPTS) continue
            } else {
                baseScript = UnicodeScript.of(cp)
            }
            // Zero-width joiners and the Arabic tatweel are layout, not letters: "می‌روم" and "میروم" are one word.
            if (cp == 0x200C || cp == 0x200D || cp == 0x0640) continue
            // Full-width forms (ＡＢＣ１２３, the ideographic space) are common in CJK metadata.
            if (cp in 0xFF01..0xFF5E) cp -= 0xFEE0
            if (cp == 0x3000) cp = ' '.code
            out.appendCodePoint(cp)
        }
        return Normalizer.normalize(out, Normalizer.Form.NFC).lowercase()
    }

    private fun addWord(
        word: String,
        out: MutableSet<String>,
    ) {
        val plain = StringBuilder()
        val run = ArrayList<String>()
        var lastWasUnspaced = false

        fun flushPlain() {
            if (plain.isNotEmpty()) out += plain.toString()
            plain.setLength(0)
        }

        fun flushRun() {
            if (run.size == 1) out += run[0]
            for (k in 0 until run.size - 1) out += run[k] + run[k + 1]
            run.clear()
        }

        var i = 0
        while (i < word.length) {
            val cp = word.codePointAt(i)
            val piece = word.substring(i, i + Character.charCount(cp))
            i += piece.length
            when {
                isMark(cp) -> {
                    // A mark belongs to the character before it.
                    if (lastWasUnspaced && run.isNotEmpty()) {
                        run[run.lastIndex] = run[run.lastIndex] + piece
                    } else {
                        plain.append(piece)
                    }
                }
                UnicodeScript.of(cp) in UNSPACED_SCRIPTS -> {
                    flushPlain()
                    run += piece
                    lastWasUnspaced = true
                }
                else -> {
                    flushRun()
                    plain.append(piece)
                    lastWasUnspaced = false
                }
            }
        }
        flushPlain()
        flushRun()
    }
}
