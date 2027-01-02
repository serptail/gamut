package com.gamut.feature.playerui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LongState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val WAITING = 0.45f

private const val FRONT_EM = 0.85f

private const val RISE_EM = 0.03f
private const val RISE_WEIGHT_EM = 0.035f
private const val GROW_WEIGHT = 0.025f
private const val HALO_EM = 0.3f
private const val HALO = 0.4f

@Composable
internal fun LyricInk(
    line: FlowLine,
    clock: LongState,
    style: TextStyle,
    modifier: Modifier = Modifier,
    cue: LineCue? = null,
    lit: Color = Color.White,
    waiting: Color = Color.White.copy(alpha = WAITING),
    lifts: Boolean = true,
    room: Dp = 0.dp,
    maxLines: Int = Int.MAX_VALUE,
    onLaidOut: (TextLayoutResult) -> Unit = {},
) {
    val sung = remember(line) { line.lit() }
    val measurer = rememberTextMeasurer()
    val page = remember { InkPage() }
    val sheet = remember(sung, style, measurer) { InkSheet(sung, measurer) }
    val time by rememberLineTime(sung, cue, clock)
    Text(
        text = sung.text,
        style = style,
        color = waiting,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = {
            page.layout = it
            onLaidOut(it)
        },
        modifier =
            modifier.padding(room).drawWithContent {
                val pieces = sheet.pieces(page.layout)
                if (pieces == null) {
                    drawContent()
                } else {
                    val at = time
                    pieces.forEach { drawPiece(it, at, waiting, lit, lifts) }
                }
            },
    )
}

@Composable
private fun rememberLineTime(
    line: FlowLine,
    cue: LineCue?,
    clock: LongState,
): State<Long> =
    remember(line, cue, clock) {
        val from = minOf(line.firstSoundMs, cue?.wakeMs ?: Long.MAX_VALUE) - 400L
        val to = maxOf((line.lastSoundMs ?: line.timeMs) + 2_500L, cue?.sleepMs ?: 0L)
        derivedStateOf { clock.longValue.coerceIn(from, to) }
    }

private class InkPiece(
    val word: FlowWord,
    val firstLetter: Int,
    val text: TextLayoutResult,
    val x: Float,
    val y: Float,
    val rtl: Boolean,
    val reach: FloatArray,
) {
    val width: Float get() = reach.last()

    fun reachAt(letters: Float): Float {
        val at = (letters - firstLetter).coerceIn(0f, reach.lastIndex.toFloat())
        val whole = at.toInt().coerceAtMost(reach.lastIndex - 1)
        return reach[whole] + (reach[whole + 1] - reach[whole]) * (at - whole)
    }
}

private class InkPage {
    var layout: TextLayoutResult? = null
}

private class InkSheet(
    private val line: FlowLine,
    private val measurer: TextMeasurer,
) {
    private var cutFrom: TextLayoutResult? = null
    private var cut: List<InkPiece> = emptyList()

    fun pieces(layout: TextLayoutResult?): List<InkPiece>? {
        val whole = layout?.takeIf { it.layoutInput.text.text == line.text } ?: return null
        if (whole !== cutFrom) {
            cut = cut(whole)
            cutFrom = whole
        }
        return cut.takeIf { it.isNotEmpty() }
    }

    private fun cut(whole: TextLayoutResult): List<InkPiece> {
        val text = whole.layoutInput.text.text
        val style = whole.layoutInput.style.copy(textAlign = TextAlign.Left)

        fun measure(part: String) = measurer.measure(part, style, TextOverflow.Visible, softWrap = false, maxLines = 1, skipCache = true)
        val out = ArrayList<InkPiece>(line.words.size + 2)
        line.spans.forEachIndexed { index, span ->
            val word = line.words[index]
            var from = span.first
            while (from <= span.last && from < text.length) {
                val row = whole.getLineForOffset(from)
                val seen = whole.getLineEnd(row, visibleEnd = true)
                val cutShort = whole.isLineEllipsized(row)
                val to = minOf(span.last + 1, seen)
                if (to > from) {
                    val boxes = (from until to).map { whole.getBoundingBox(it) }
                    val left = boxes.minOf { it.left }
                    val right = boxes.maxOf { it.right }
                    val rtl = whole.getBidiRunDirection(from) == ResolvedTextDirection.Rtl
                    val reach = FloatArray(boxes.size + 1)
                    boxes.forEachIndexed { i, box ->
                        reach[i + 1] = maxOf(reach[i], if (rtl) right - box.left else box.right - left)
                    }
                    val part = text.substring(from, to)
                    val sprite = measure(if (cutShort && to == seen) "$part\u2026" else part)
                    out +=
                        InkPiece(
                            word = word,
                            firstLetter = from - span.first,
                            text = sprite,
                            x = left,
                            y = whole.getLineBaseline(row) - sprite.firstBaseline,
                            rtl = rtl,
                            reach = reach,
                        )
                }
                if (cutShort && to == seen) return out
                from = maxOf(to, whole.getLineEnd(row), from + 1)
            }
        }
        return out
    }
}

private fun DrawScope.drawPiece(
    piece: InkPiece,
    at: Long,
    waiting: Color,
    lit: Color,
    lifts: Boolean,
) {
    val em =
        piece.text.layoutInput.style.fontSize
            .toPx()
    val word = piece.word
    val front = frontAt(piece.reachAt(word.lettersAt(at)), piece.width, FRONT_EM * em, finished = at >= word.endMs)
    val swell = if (lifts) word.swell(at) else 0f
    val weight = word.weight
    val rise = (RISE_EM + RISE_WEIGHT_EM * weight) * em * swell
    val scale = 1f + GROW_WEIGHT * weight * swell
    val halo = HALO * weight * swell.coerceIn(0f, 1f)
    val shadow =
        if (front != InkFront.Waiting && halo > 0.02f) {
            Shadow(lit.copy(alpha = lit.alpha * halo), Offset.Zero, HALO_EM * em)
        } else {
            piece.text.layoutInput.style.shadow ?: Shadow.None
        }
    withTransform({
        translate(piece.x, piece.y - rise)
        if (scale != 1f) scale(scale, scale, Offset(piece.width / 2f, piece.text.firstBaseline))
    }) {
        when (front) {
            InkFront.Waiting -> {
                drawText(piece.text, color = waiting, shadow = shadow)
            }

            InkFront.Lit -> {
                drawText(piece.text, color = lit, shadow = shadow)
            }

            is InkFront.Passing -> {
                val from = if (piece.rtl) piece.width - front.litTo else front.litTo
                val to = if (piece.rtl) piece.width - front.waitingFrom else front.waitingFrom
                drawText(
                    piece.text,
                    brush = Brush.linearGradient(listOf(lit, waiting), Offset(from, 0f), Offset(to, 0f)),
                    alpha = 1f,
                    shadow = shadow,
                )
            }
        }
    }
}

internal fun isRtl(text: String): Boolean {
    val lean =
        text.sumOf { c ->
            when (Character.getDirectionality(c)) {
                Character.DIRECTIONALITY_LEFT_TO_RIGHT -> -1L
                Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> 1L
                else -> 0L
            }
        }
    return lean > 0L
}

internal fun TextStyle.forLyric(
    text: String,
    centered: Boolean = false,
): TextStyle {
    val rtl = isRtl(text)
    return copy(
        textAlign =
            when {
                centered -> TextAlign.Center
                rtl -> TextAlign.Right
                else -> TextAlign.Left
            },
        textDirection = if (rtl) TextDirection.Rtl else TextDirection.Ltr,
    )
}
