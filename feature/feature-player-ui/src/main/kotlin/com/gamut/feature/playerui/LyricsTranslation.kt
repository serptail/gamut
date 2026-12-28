package com.gamut.feature.playerui

import android.content.Context
import android.util.Log
import android.util.LruCache
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

internal enum class TranslationStatus { IDLE, WORKING, DONE, SAME_LANGUAGE, FAILED }

internal object LyricsTranslation {
    private const val PREFS = "lyrics_translation"
    private const val KEY = "enabled"
    private const val KEY_LANGUAGE = "language"
    private const val ENDPOINT = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&dt=t&tl="
    private const val CHUNK_CHARS = 1500
    private const val TAG = "LyricsTranslation"
    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android) Gamut"

    var enabled by mutableStateOf(false)
        private set
    var status by mutableStateOf(TranslationStatus.IDLE)

    private var chosenLanguage by mutableStateOf("")
    var pickerOpen by mutableStateOf(false)

    var announce = false
    var attempt by mutableStateOf(0)
        private set

    private val cache = LruCache<String, List<String>>(20)

    fun load(context: Context) {
        val prefs = prefs(context)
        enabled = prefs.getBoolean(KEY, false)
        chosenLanguage = prefs.getString(KEY_LANGUAGE, "").orEmpty()
    }

    fun onButtonClick(context: Context) {
        when {
            enabled && status == TranslationStatus.FAILED -> {
                announce = true
                attempt++
            }

            enabled -> turnOff(context)
            chosenLanguage.isEmpty() -> pickerOpen = true
            else -> turnOn(context, chosenLanguage)
        }
    }

    fun turnOn(
        context: Context,
        language: String,
    ) {
        announce = true
        chosenLanguage = language
        enabled = true
        status = TranslationStatus.IDLE
        attempt++
        prefs(context).edit().putBoolean(KEY, true).putString(KEY_LANGUAGE, language).apply()
    }

    fun turnOff(context: Context) {
        enabled = false
        status = TranslationStatus.IDLE
        prefs(context).edit().putBoolean(KEY, false).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun targetLanguage(): String = chosenLanguage.ifEmpty { deviceLanguage() }

    fun languageName(code: String = targetLanguage()): String = TranslationLanguages.firstOrNull { it.code == code }?.name ?: code

    fun deviceLanguage(): String {
        val locale = Locale.getDefault()
        return when (locale.language) {
            "zh" -> if (locale.script == "Hant" || locale.country in setOf("TW", "HK", "MO")) "zh-TW" else "zh-CN"
            "in" -> "id"
            "he" -> "iw"
            "ji" -> "yi"
            "jv" -> "jw"
            "fil" -> "tl"
            "nb", "nn" -> "no"
            else -> locale.language
        }
    }

    fun cached(key: String): List<String>? = cache.get(key)

    suspend fun translate(
        key: String,
        texts: List<String>,
        language: String,
    ): List<String>? =
        cache.get(key) ?: withContext(Dispatchers.IO) {
            runCatching {
                val chunks = mutableListOf<MutableList<String>>()
                var size = 0
                texts.filter { it.isNotBlank() }.forEach {
                    if (chunks.isEmpty() || size + it.length > CHUNK_CHARS) {
                        chunks.add(mutableListOf())
                        size = 0
                    }
                    chunks.last().add(it)
                    size += it.length + 1
                }
                val translated = chunks.flatMap { translateChunk(it, language) }.iterator()
                texts.map { if (it.isBlank()) it else translated.next() }
            }.onFailure { Log.w(TAG, "Translation failed", it) }.getOrNull()?.also { cache.put(key, it) }
        }

    private fun translateChunk(
        lines: List<String>,
        language: String,
    ): List<String> {
        val joined = request(lines.joinToString("\n"), language).split("\n").map { it.trim() }
        if (joined.size == lines.size) return joined
        Log.w(TAG, "Sent ${lines.size} lines, got ${joined.size}; translating one by one")
        return lines.map { request(it, language) }
    }

    private fun request(
        text: String,
        language: String,
    ): String {
        val connection = URL(ENDPOINT + language).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.doOutput = true
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8")
            val body = "q=" + URLEncoder.encode(text, "UTF-8")
            connection.outputStream.use { it.write(body.toByteArray()) }
            check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
            val segments = JSONArray(connection.inputStream.bufferedReader().use { it.readText() }).getJSONArray(0)
            return (0 until segments.length()).joinToString("") { segments.getJSONArray(it).getString(0) }.trim()
        } finally {
            connection.disconnect()
        }
    }
}

private fun translatedState(
    source: LyricsState.Loaded,
    texts: List<String>,
): LyricsState.Loaded =
    LyricsState.Loaded(
        source.lines.mapIndexed { i, line ->
            val text = texts[i].trim()
            if (text.isBlank() || text.equals(line.text.trim(), ignoreCase = true)) {
                line
            } else {
                line.copy(
                    text = text,
                    original = line.text,
                    words = timeTranslatedWords(text, line.words),
                    originalWords = line.words,
                )
            }
        },
        source.isSynced,
    )

@Composable
internal fun rememberTranslatedLyrics(state: LyricsState): LyricsState {
    val context = LocalContext.current
    remember {
        LyricsTranslation.load(context.applicationContext)
        TranslationDisplay.load(context.applicationContext)
    }
    val hideOriginal = TranslationDisplay.hideOriginal
    val on = LyricsTranslation.enabled
    val language = LyricsTranslation.targetLanguage()
    val loaded = state as? LyricsState.Loaded
    val key = loaded?.let { source -> language + source.lines.joinToString("\n") { it.text } }
    var texts by remember(key, on) { mutableStateOf(key?.takeIf { on }?.let(LyricsTranslation::cached)) }
    LaunchedEffect(key, on, LyricsTranslation.attempt) {
        if (!on || loaded == null || key == null) {
            LyricsTranslation.status = TranslationStatus.IDLE
            return@LaunchedEffect
        }
        if (texts == null) {
            LyricsTranslation.status = TranslationStatus.WORKING
            texts = LyricsTranslation.translate(key, loaded.lines.map { it.text }, language)
        }
        val result = texts
        LyricsTranslation.status =
            when {
                result == null -> TranslationStatus.FAILED
                translatedState(loaded, result).lines.all { it.original == null } -> TranslationStatus.SAME_LANGUAGE
                else -> TranslationStatus.DONE
            }
    }
    val status = LyricsTranslation.status
    LaunchedEffect(status) {
        val message =
            when (status) {
                TranslationStatus.FAILED -> "Couldn't translate the lyrics. Tap the translate icon to retry."
                TranslationStatus.SAME_LANGUAGE -> "These lyrics are already in ${LyricsTranslation.languageName()}"
                TranslationStatus.DONE -> null
                else -> return@LaunchedEffect
            }
        val wanted = LyricsTranslation.announce
        LyricsTranslation.announce = false
        if (!wanted || message == null) return@LaunchedEffect
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
    return remember(state, texts, hideOriginal) {
        val result = texts
        if (loaded == null || result == null || result.size != loaded.lines.size) {
            state
        } else {
            val translated = translatedState(loaded, result)
            if (hideOriginal) translated.withoutOriginals() else translated
        }
    }
}
