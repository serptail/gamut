package com.gamut.feature.playerui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

internal fun isRtl(text: String): Boolean {
    var rtlCount = 0
    var ltrCount = 0
    for (ch in text) {
        val code = ch.code
        if (code in 0xFB1D..0xFB4F) return true
        when (Character.getDirectionality(ch)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC,
            -> rtlCount++

            Character.DIRECTIONALITY_LEFT_TO_RIGHT -> ltrCount++

            else -> Unit
        }
    }
    return rtlCount > ltrCount
}

internal fun flowVoiceStyle(
    base: TextStyle,
    text: String,
): TextStyle {
    val rtl = isRtl(text)
    return base.copy(
        textAlign = if (rtl) TextAlign.Right else TextAlign.Left,
        textDirection = if (rtl) TextDirection.Rtl else TextDirection.Ltr,
    )
}

internal const val UNSUNG_ALPHA = 0.45f
internal const val UNSUNG_ALPHA_STRIP = 0.55f

internal const val GLOW_ALPHA = 0.62f

internal val GLOW_RADIUS = 6.dp

internal val GLOW_ROOM = 10.dp

private val WIPE_FEATHER = 30.dp

private val WORD_RISE = 2.dp

private const val PHASE_BEFORE = 0
private const val PHASE_MOVING = 1
private const val PHASE_AFTER = 2

@Composable
internal fun SweptFlowLine(
    line: FlowLine,
    clock: MutableLongState,
    style: TextStyle,
    dimAlpha: Float,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    glowAlpha: Float = 0f,
    glowRadius: Dp = GLOW_RADIUS,
    glowRoom: Dp = 0.dp,
    feather: Boolean = false,
    rise: Boolean = true,
    color: Color = Color.White,
    dimColor: Color = color,
    centered: Boolean = false,
) {
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    val pick = remember { RowPick() }

    val growth = remember { CharGrowth() }

    val measurer = rememberTextMeasurer()
    val rows = remember(layout) { layout?.let { measurer.isolateRows(it) }.orEmpty() }

    val phase =
        remember(line, clock) {
            derivedStateOf(structuralEqualityPolicy()) {
                val now = clock.longValue
                when {
                    now < line.animatesFromMs -> PHASE_BEFORE
                    now > line.animatesUntilMs -> PHASE_AFTER
                    else -> PHASE_MOVING
                }
            }
        }
    val drawnAt: () -> Long = {
        when (phase.value) {
            PHASE_MOVING -> clock.longValue
            PHASE_BEFORE -> line.animatesFromMs - 1
            else -> line.animatesUntilMs + 1
        }
    }

    val room = if (glowRoom > 0.dp) Modifier.padding(glowRoom) else Modifier

    val riseAgainst: (Modifier) -> Modifier = { inner ->
        if (!rise) {
            inner
        } else {
            Modifier
                .drawWithContent {
                    val measured = layout
                    if (measured == null || line.words.isEmpty()) {
                        drawContent()
                    } else {
                        riseWith(
                            layout = measured,
                            line = line,
                            positionMs = drawnAt(),
                            inset = glowRoom.toPx(),
                            peak = WORD_RISE.toPx(),
                            growth = growth,
                            rows = rows,
                            pick = pick,
                        )
                    }
                }.then(inner)
        }
    }

    val sweep =
        Modifier.drawWithContent {
            val position = drawnAt()
            val measured = layout
            when {
                position >= line.endMs -> drawPicked(rows, pick, color)
                position <= line.timeMs -> Unit
                measured != null -> sweepTo(measured, rows, pick, color, line.revealedChars(position), line.sweepSpans, feather)
            }
        }

    val dimSweep =
        Modifier.drawWithContent {
            val position = drawnAt()
            val measured = layout
            val dim = dimColor.copy(alpha = 1f)
            when {
                dimColor != color && position >= line.endMs -> Unit
                dimColor == color || position <= line.timeMs || measured == null -> drawPicked(rows, pick, dim)
                else -> unsungOnly(measured, rows, pick, dim, line.revealedChars(position), line.sweepSpans)
            }
        }

    val right = isRtl(line.text)
    Box(
        modifier,
        contentAlignment =
            when {
                centered -> androidx.compose.ui.Alignment.TopCenter
                right -> AbsoluteAlignment.TopRight
                else -> AbsoluteAlignment.TopLeft
            },
    ) {
        Text(
            text = line.text,
            style = style,
            color = dimColor.copy(alpha = 1f),
            maxLines = maxLines,
            overflow = overflow,
            onTextLayout = { layout = it },
            modifier = riseAgainst(Modifier.fadeAsWhole(dimAlpha * dimColor.alpha).then(room).then(dimSweep)),
        )
        if (glowAlpha > 0.01f) {
            Text(
                text = line.text,
                style = style,
                color = color,
                maxLines = maxLines,
                overflow = overflow,
                modifier =
                    Modifier
                        .graphicsLayer { alpha = glowAlpha }
                        .blur(glowRadius, BlurredEdgeTreatment.Unbounded)
                        .then(room)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            val measured = layout ?: return@drawWithContent
                            glowGrown(
                                layout = measured,
                                line = line,
                                positionMs = drawnAt(),
                                inset = glowRoom.toPx(),
                                peak = WORD_RISE.toPx(),
                                growth = growth,
                                rows = rows,
                                color = color,
                            )
                        },
            )
        }
        Text(
            text = line.text,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            modifier = riseAgainst(room.then(sweep)),
        )
    }
}

private val LAYER_BLEED = 48.dp

private fun ContentDrawScope.glowGrown(
    layout: TextLayoutResult,
    line: FlowLine,
    positionMs: Long,
    inset: Float,
    peak: Float,
    growth: CharGrowth,
    rows: List<TextLayoutResult>,
    color: Color,
) {
    if (rows.size != layout.lineCount || !line.isGrowing(positionMs)) return
    val em =
        layout.layoutInput.style.fontSize
            .toPx()
    val length = layout.layoutInput.text.length
    for (word in line.growingWords) {
        if (positionMs < word.startMs || positionMs > word.restsAtMs) continue
        val span = line.wordSpans[word.index]
        val fall = line.wordFall(word.index, positionMs)
        for (char in span.first..minOf(span.last, length - 1)) {
            word.sampleInto(char - span.first, positionMs, growth)
            if (growth.bloom <= 0.01f) continue
            val visualLine = layout.getLineForOffset(char)
            val box = layout.getBoundingBox(char)
            val from = box.left + inset
            val to = box.right + inset
            if (to <= from) continue
            val dx = growth.shift * em
            val dy = -growth.rise * peak * fall
            val rowTop = layout.getLineTop(visualLine) + inset
            val bottom = layout.getLineBottom(visualLine) + inset
            val overhang = (to - from) * (growth.scale - 1f) / 2f
            val bleed = LAYER_BLEED.toPx()
            clipRect(left = from - overhang + dx, top = -bleed, right = to + overhang + dx, bottom = size.height + bleed) {
                inLayer(1f) {
                    translate(left = dx, top = dy) {
                        scale(
                            growth.scale,
                            growth.scale,
                            Offset((from + to) / 2f, (rowTop + bottom) / 2f),
                        ) {
                            drawText(rows[visualLine], color = color)
                        }
                    }
                    drawRect(
                        color = Color.White.copy(alpha = growth.bloom),
                        blendMode = BlendMode.DstIn,
                    )
                }
            }
        }
    }
}

private fun ContentDrawScope.riseWith(
    layout: TextLayoutResult,
    line: FlowLine,
    positionMs: Long,
    inset: Float,
    peak: Float,
    growth: CharGrowth,
    rows: List<TextLayoutResult>,
    pick: RowPick,
) {
    if (rows.size != layout.lineCount || !line.isLifted(positionMs)) {
        drawContent()
        return
    }
    val em =
        layout.layoutInput.style.fontSize
            .toPx()
    val bleed = LAYER_BLEED.toPx()
    for (visualLine in 0 until layout.lineCount) {
        val lineStart = layout.getLineStart(visualLine)
        val lineEnd = layout.getLineEnd(visualLine, visibleEnd = true)
        val top = layout.getLineTop(visualLine) + inset
        val bottom = layout.rowBottom(visualLine, em) + inset
        val lifted =
            line.words.indices
                .mapNotNull { index ->
                    val span = line.wordSpans[index]
                    val start = maxOf(span.first, lineStart)
                    val end = minOf(span.last + 1, lineEnd)
                    if (start >= end || layout.getBidiRunDirection(start) == ResolvedTextDirection.Rtl) return@mapNotNull null
                    val held = line.growingAt(index)?.takeIf { positionMs in it.startMs..it.restsAtMs }
                    val lift = line.wordLift(index, positionMs)
                    if (held == null && lift <= 0.01f) return@mapNotNull null
                    val (from, to) = layout.spanBounds(start, end) ?: return@mapNotNull null
                    LiftedWord(start, end, from + inset, to + inset, lift, held)
                }.sortedBy { it.left }
        pick.row = visualLine
        var edge = -bleed
        for (word in lifted) {
            sliceRisen(edge, word.left, 0f)
            if (word.held != null) {
                growEach(layout, word.held, line, positionMs, word.start, word.end, top, bottom, inset, peak, em, growth)
            } else {
                sliceRisen(word.left, word.right, -word.lift * peak)
            }
            edge = word.right
        }
        sliceRisen(edge, size.width + bleed, 0f)
    }
    pick.row = -1
}

@Suppress("LongParameterList")
private fun ContentDrawScope.growEach(
    layout: TextLayoutResult,
    word: GrowingWord,
    line: FlowLine,
    positionMs: Long,
    start: Int,
    end: Int,
    top: Float,
    bottom: Float,
    inset: Float,
    peak: Float,
    em: Float,
    growth: CharGrowth,
) {
    val fall = line.wordFall(word.index, positionMs)
    val first = line.wordSpans[word.index].first
    val middle = (top + bottom) / 2f
    for (char in start until end) {
        word.sampleInto(char - first, positionMs, growth)
        val box = layout.getBoundingBox(char)
        val from = box.left + inset
        val to = box.right + inset
        if (to <= from) continue
        val dx = growth.shift * em
        val dy = -growth.rise * peak * fall
        val overhang = (to - from) * (growth.scale - 1f) / 2f
        clipShiftedDown(
            left = from - overhang + dx,
            right = to + overhang + dx,
            dy = dy,
        ) {
            translate(left = dx) {
                scale(growth.scale, growth.scale, Offset((from + to) / 2f, middle)) {
                    this@growEach.drawContent()
                }
            }
        }
    }
}

private fun TextLayoutResult.rowBottom(
    visualLine: Int,
    em: Float,
): Float =
    if (visualLine < lineCount - 1) {
        getLineTop(visualLine + 1)
    } else {
        maxOf(getLineBottom(visualLine), getLineBaseline(visualLine) + em * 0.3f)
    }

private fun TextMeasurer.isolateRows(layout: TextLayoutResult): List<TextLayoutResult> {
    if (layout.lineCount < 2) return listOf(layout)
    val input = layout.layoutInput
    val width = ceil(layout.multiParagraph.width).toInt()
    val hidden = SpanStyle(color = Color.Transparent)
    return List(layout.lineCount) { row ->
        val start = layout.getLineStart(row)
        val end = layout.getLineEnd(row, visibleEnd = false)
        measure(
            text =
                buildAnnotatedString {
                    append(input.text)
                    if (start > 0) addStyle(hidden, 0, start)
                    if (end < input.text.length) addStyle(hidden, end, input.text.length)
                },
            style = input.style,
            overflow = input.overflow,
            softWrap = input.softWrap,
            maxLines = input.maxLines,
            constraints = Constraints(minWidth = width, maxWidth = width),
            layoutDirection = input.layoutDirection,
            density = input.density,
            fontFamilyResolver = input.fontFamilyResolver,
            skipCache = true,
        )
    }
}

private inline fun DrawScope.inLayer(
    alpha: Float,
    block: () -> Unit,
) {
    val bleed = LAYER_BLEED.toPx()
    drawIntoCanvas { canvas ->
        canvas.saveLayer(
            Rect(-bleed, -bleed, size.width + bleed, size.height + bleed),
            Paint().apply { this.alpha = alpha },
        )
        block()
        canvas.restore()
    }
}

internal fun Modifier.fadeAsWhole(alpha: Float): Modifier =
    drawWithContent {
        if (alpha >= 1f) {
            drawContent()
        } else {
            inLayer(alpha.coerceAtLeast(0f)) { drawContent() }
        }
    }

private fun DrawScope.drawRow(
    row: TextLayoutResult,
    color: Color,
    left: Float = -LAYER_BLEED.toPx(),
    right: Float = size.width + LAYER_BLEED.toPx(),
) {
    val bleed = LAYER_BLEED.toPx()
    clipRect(left = left, top = -bleed, right = right, bottom = size.height + bleed) {
        drawText(row, color = color)
    }
}

private fun ContentDrawScope.sliceRisen(
    from: Float,
    to: Float,
    dy: Float,
) {
    if (to <= from) return
    clipShiftedDown(left = from, right = to, dy = dy) {
        this@sliceRisen.drawContent()
    }
}

private inline fun ContentDrawScope.clipShiftedDown(
    left: Float,
    right: Float,
    dy: Float,
    crossinline block: ContentDrawScope.() -> Unit,
) {
    val scope = this
    val bleed = LAYER_BLEED.toPx()
    clipRect(left = left, top = -bleed, right = right, bottom = size.height + bleed) {
        translate(top = dy) { scope.block() }
    }
}

private class RowPick {
    var row = -1
}

private class LiftedWord(
    val start: Int,
    val end: Int,
    val left: Float,
    val right: Float,
    val lift: Float,
    val held: GrowingWord?,
)

private fun ContentDrawScope.drawPicked(
    rows: List<TextLayoutResult>,
    pick: RowPick,
    color: Color,
) {
    val row = rows.getOrNull(pick.row)
    if (row == null) drawContent() else drawRow(row, color)
}

private fun TextLayoutResult.spanBounds(
    start: Int,
    end: Int,
): Pair<Float, Float>? {
    var left = Float.POSITIVE_INFINITY
    var right = Float.NEGATIVE_INFINITY
    for (index in start until end) {
        val box = getBoundingBox(index)
        if (box.width <= 0f) continue
        left = minOf(left, box.left)
        right = maxOf(right, box.right)
    }
    return if (left < right) left to right else null
}

private class Sung(
    val solid: Path,
    val fadeFrom: Float,
    val fadeTo: Float,
)

private fun ContentDrawScope.sungOn(
    layout: TextLayoutResult,
    visualLine: Int,
    revealedChars: Float,
    spans: List<IntRange>,
    featherPx: Float,
): Sung {
    val bleed = LAYER_BLEED.toPx()
    val lineStart = layout.getLineStart(visualLine)
    val lineEnd = layout.getLineEnd(visualLine, visibleEnd = true)
    val solid = Path()
    var fadeFrom = 0f
    var fadeTo = 0f

    fun add(
        left: Float,
        right: Float,
    ) {
        if (right > left) solid.addRect(Rect(left, -bleed, right, size.height + bleed))
    }

    if (revealedChars >= lineEnd) {
        add(-bleed, size.width + bleed)
        return Sung(solid, fadeFrom, fadeTo)
    }

    var runStart = lineStart
    while (runStart < lineEnd && runStart < revealedChars) {
        val direction = layout.getBidiRunDirection(runStart)
        var runEnd = runStart + 1
        while (runEnd < lineEnd && layout.getBidiRunDirection(runEnd) == direction) runEnd++
        val run = layout.spanBounds(runStart, runEnd)
        if (run != null) {
            val left = if (run.first <= layout.getLineLeft(visualLine) + 1f) -bleed else run.first
            val right = if (run.second >= layout.getLineRight(visualLine) - 1f) size.width + bleed else run.second
            if (revealedChars >= runEnd) {
                add(left, right)
            } else {
                val at = revealedChars.toInt()
                val span = spans.firstOrNull { at in it }
                val from = maxOf(span?.first ?: at, runStart)
                val to = minOf(span?.let { it.last + 1 } ?: (at + 1), runEnd)
                val piece = layout.spanBounds(from, to)
                if (piece != null) {
                    val through = ((revealedChars - from) / (to - from)).coerceIn(0f, 1f)
                    val width = (piece.second - piece.first) * through
                    if (direction == ResolvedTextDirection.Rtl) {
                        val edge = piece.second - width
                        add(edge, right)
                        fadeFrom = edge
                        fadeTo = maxOf(edge - featherPx, run.first)
                    } else {
                        val edge = piece.first + width
                        add(left, edge)
                        fadeFrom = edge
                        fadeTo = minOf(edge + featherPx, run.second)
                    }
                }
            }
        }
        runStart = runEnd
    }
    return Sung(solid, fadeFrom, fadeTo)
}

private fun ContentDrawScope.unsungOnly(
    layout: TextLayoutResult,
    rows: List<TextLayoutResult>,
    pick: RowPick,
    color: Color,
    revealedChars: Float,
    spans: List<IntRange>,
) {
    if (revealedChars <= 0f || rows.size != layout.lineCount) {
        drawPicked(rows, pick, color)
        return
    }
    for (visualLine in 0 until layout.lineCount) {
        if (pick.row >= 0 && pick.row != visualLine) continue
        val sung = sungOn(layout, visualLine, revealedChars, spans, 0f)
        clipPath(sung.solid, ClipOp.Difference) { drawRow(rows[visualLine], color) }
    }
}

private fun ContentDrawScope.sweepTo(
    layout: TextLayoutResult,
    rows: List<TextLayoutResult>,
    pick: RowPick,
    color: Color,
    revealedChars: Float,
    spans: List<IntRange>,
    feather: Boolean,
) {
    if (revealedChars <= 0f) return
    if (rows.size != layout.lineCount) {
        drawContent()
        return
    }
    val featherPx = if (feather) WIPE_FEATHER.toPx() else 0f
    for (visualLine in 0 until layout.lineCount) {
        if (pick.row >= 0 && pick.row != visualLine) continue
        val sung = sungOn(layout, visualLine, revealedChars, spans, featherPx)
        clipPath(sung.solid) { drawRow(rows[visualLine], color) }

        val left = minOf(sung.fadeFrom, sung.fadeTo)
        val right = maxOf(sung.fadeFrom, sung.fadeTo)
        if (right - left < 0.5f) continue
        val bleed = LAYER_BLEED.toPx()
        inLayer(1f) {
            drawRow(rows[visualLine], color, left = left, right = right)
            drawRect(
                brush =
                    Brush.horizontalGradient(
                        0f to Color.White,
                        1f to Color.Transparent,
                        startX = sung.fadeFrom,
                        endX = sung.fadeTo,
                    ),
                topLeft = Offset(left, -bleed),
                size = Size(right - left, size.height + bleed * 2),
                blendMode = BlendMode.DstIn,
            )
        }
    }
}
