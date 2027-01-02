package com.gamut.feature.playerui

import androidx.compose.runtime.Immutable
import com.gamut.core.designsystem.MotionMath
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.sqrt

@Immutable
internal data class FlowWord(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val syllables: List<LyricsSyllable> = emptyList(),
) {
    private val lengthMs: Long get() = (endMs - startMs).coerceAtLeast(1L)

    fun lettersAt(positionMs: Long): Float {
        if (positionMs <= startMs) return 0f
        if (positionMs >= endMs) return text.length.toFloat()
        if (syllables.isEmpty()) return text.length * (positionMs - startMs).toFloat() / lengthMs
        var furthest = 0f
        for (beat in syllables) {
            if (beat.startMs > positionMs) continue
            val through = (positionMs - beat.startMs).toFloat() / (beat.endMs - beat.startMs).coerceAtLeast(1L)
            furthest = maxOf(furthest, beat.startChar + (beat.endChar - beat.startChar) * through.coerceIn(0f, 1f))
        }
        return furthest
    }

    val weight: Float
        get() {
            val perLetter = lengthMs.toFloat() / text.length.coerceAtLeast(1)
            return ramp(lengthMs.toFloat(), 420f, 1_500f) * ramp(perLetter, 60f, 150f)
        }

    fun swell(positionMs: Long): Float =
        springAt(positionMs - startMs + SWELL_LEAD_MS, 0.6f) -
            springAt(positionMs - maxOf(endMs, startMs + SWELL_MIN_MS) - SWELL_REST_MS, 0.9f)

    private companion object {
        const val SWELL_LEAD_MS = 70L
        const val SWELL_MIN_MS = 180L
        const val SWELL_REST_MS = 60L
    }
}

@Immutable
internal data class FlowLine(
    val timeMs: Long,
    val text: String,
    val words: List<FlowWord> = emptyList(),
    val explicitEndMs: Long? = null,
    val original: FlowLine? = null,
) {
    val isGap: Boolean get() = text.isEmpty()
    val isWordSynced: Boolean get() = words.isNotEmpty()
    val firstSoundMs: Long get() = minOf(timeMs, words.firstOrNull()?.startMs ?: timeMs)

    val lastSoundMs: Long? get() = (words.maxOfOrNull { it.endMs } ?: explicitEndMs)?.takeIf { it > timeMs }

    val spans: List<IntRange> by lazy(LazyThreadSafetyMode.NONE) {
        var from = 0
        val starts =
            words.map { word ->
                val at = text.indexOf(word.text, from).takeIf { it >= 0 } ?: from.coerceAtMost(text.length)
                from = (at + word.text.length).coerceAtMost(text.length)
                at
            }
        starts.mapIndexed { i, at ->
            val start = if (i == 0) 0 else at
            var end = starts.getOrNull(i + 1) ?: text.length
            while (end > start && text[end - 1].isWhitespace()) end--
            start until end
        }
    }

    fun lit(): FlowLine {
        if (isWordSynced || isGap) return this
        val parts = text.split(' ').filter { it.isNotEmpty() }
        val step = (WASH_MS / parts.size.coerceAtLeast(1)).coerceAtMost(WASH_STEP_MS)
        return copy(words = parts.mapIndexed { i, part -> FlowWord(timeMs + i * step, timeMs + i * step + WASH_WORD_MS, part) })
    }

    private companion object {
        const val WASH_MS = 420L
        const val WASH_STEP_MS = 55L
        const val WASH_WORD_MS = 190L
    }
}

@Immutable
internal class LineCue(
    val focusMs: Long,
    val soundMs: Long,
    val restMs: Long,
) {
    fun presence(positionMs: Long): Float = ramp((positionMs - soundMs).toFloat(), -READY_MS, 0f) * warmth(positionMs)

    fun warmth(positionMs: Long): Float = 1f - springAt(positionMs - restMs, 0.7f)

    val wakeMs: Long get() = soundMs - 600L
    val sleepMs: Long get() = restMs + 2_200L

    private companion object {
        const val READY_MS = 170f
    }
}

@Immutable
internal class LyricTimeline(
    val lines: List<FlowLine>,
) {
    val cues: List<LineCue>

    init {
        val focus = LongArray(lines.size)
        lines.forEachIndexed { i, line ->
            val before = lines.getOrNull(i - 1)
            val sound = line.firstSoundMs
            val free = if (before == null || before.isGap) Long.MIN_VALUE else before.lastSoundMs ?: Long.MIN_VALUE
            val start = if (line.isGap) sound else maxOf(sound - LEAD_MS, minOf(free, sound - LEAD_MIN_MS))
            focus[i] = if (i == 0) start else maxOf(start, focus[i - 1])
        }
        cues =
            lines.mapIndexed { i, line ->
                val next = focus.getOrNull(i + 1)
                LineCue(
                    focusMs = focus[i],
                    soundMs = line.firstSoundMs,
                    restMs = if (next == null) Long.MAX_VALUE / 4 else maxOf(line.lastSoundMs ?: next, next),
                )
            }
    }

    fun focusAt(positionMs: Long): Int {
        val newest = latest(positionMs) { cues[it].focusMs }
        for (i in (newest - OVERLAP_LINES).coerceAtLeast(0) until newest) {
            val end = lines[i].lastSoundMs ?: continue
            if (!lines[i].isGap && end - positionMs > OVERLAP_MS) return i
        }
        return newest
    }

    fun soloAt(positionMs: Long): Int = latest(positionMs) { maxOf(cues[it].focusMs, cues[it].soundMs - SOLO_LEAD_MS) }

    private inline fun latest(
        positionMs: Long,
        at: (Int) -> Long,
    ): Int {
        var low = 0
        var high = lines.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (at(middle) <= positionMs) low = middle + 1 else high = middle
        }
        return low - 1
    }

    private companion object {
        const val LEAD_MS = 460L
        const val LEAD_MIN_MS = 190L
        const val SOLO_LEAD_MS = 260L
        const val OVERLAP_LINES = 2
        const val OVERLAP_MS = 400L
    }
}

internal sealed interface InkFront {
    data object Waiting : InkFront

    data object Lit : InkFront

    data class Passing(
        val litTo: Float,
        val waitingFrom: Float,
    ) : InkFront
}

internal fun frontAt(
    sung: Float,
    width: Float,
    softness: Float,
    finished: Boolean,
): InkFront {
    if (finished) return InkFront.Lit
    if (sung <= 0f) return InkFront.Waiting
    val head = sung + softness * (sung / width.coerceAtLeast(1f)).coerceAtMost(1f)
    return InkFront.Passing(head - softness, head)
}

private const val BREAK_MS = 4_000L

internal fun List<FlowLine>.withInstrumentalBreaks(): List<FlowLine> =
    buildList {
        if (this@withInstrumentalBreaks.firstOrNull()?.let { it.firstSoundMs >= BREAK_MS } == true) add(FlowLine(0L, ""))
        this@withInstrumentalBreaks.forEachIndexed { i, line ->
            add(line)
            val end = line.lastSoundMs
            val next = this@withInstrumentalBreaks.getOrNull(i + 1)
            if (end != null && next != null && next.firstSoundMs - end >= BREAK_MS) add(FlowLine(end, ""))
        }
    }

internal fun ramp(
    x: Float,
    from: Float,
    to: Float,
): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun springAt(
    ms: Long,
    response: Float,
    bounce: Float = 0f,
): Float {
    if (ms <= 0L) return 0f
    val t = ms.coerceAtMost(20_000L) / 1000f
    val omega = sqrt(MotionMath.stiffness(response))
    val damping = 1f - bounce
    if (damping >= 1f) return 1f - (1f + omega * t) * exp(-omega * t)
    val damped = omega * sqrt(1f - damping * damping)
    return 1f - exp(-damping * omega * t) * (cos(damped * t) + damping * omega / damped * sin(damped * t))
}
