package com.gamut.feature.playerui

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.MotionMath
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.bounceOnPress
import com.gamut.core.designsystem.elasticColumn
import com.gamut.core.designsystem.focusRing
import com.gamut.feature.playerui.components.fadingEdges
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal fun List<LyricsLine>.toFlowLines(isSynced: Boolean): List<FlowLine> {
    fun List<LyricsWord>.flow() = map { FlowWord(it.startMs, it.endMs, it.text, it.syllables) }
    val lines =
        map { line ->
            val original = line.original?.let { FlowLine(line.timestampMs, it, line.originalWords.flow(), line.endMs) }
            FlowLine(line.timestampMs, line.text, line.words.flow(), line.endMs, original)
        }
    return if (isSynced) lines.withInstrumentalBreaks() else lines
}

@Stable
internal class FlowPlayhead(
    private val clock: PlayerClock,
    private val offsetMs: Long = LyricsSyncOffsetMs,
) {
    val positionMs: Long get() = (clock.readingMs + offsetMs).coerceAtLeast(0L)
    val readAtNanos: Long get() = clock.readingAtNanos

    val epoch: Long get() = clock.seeks.toLong()
    val rate: Double get() = clock.rate.toDouble()
}

@Composable
internal fun rememberFlowClock(
    trackKey: Any,
    playhead: FlowPlayhead,
    isPlaying: Boolean,
): LongState {
    val shown = remember(trackKey) { mutableLongStateOf(Snapshot.withoutReadObservation { playhead.positionMs }) }
    val ticker = remember(trackKey) { LyricTicker(shown.longValue) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running = isPlaying && lifecycle.isAtLeast(Lifecycle.State.STARTED)
    LaunchedEffect(ticker, playhead, running) {
        if (running) {
            ticker.unpin()
            while (true) {
                val now = withFrameNanos { it } / NANOS_PER_MS
                shown.longValue =
                    ticker.frame(now, playhead.positionMs, playhead.readAtNanos / NANOS_PER_MS, playhead.epoch, playhead.rate)
            }
        } else {
            snapshotFlow { playhead.positionMs to playhead.epoch }.collect { (position, epoch) ->
                shown.longValue = ticker.park(position, epoch)
            }
        }
    }
    return shown
}

private const val NANOS_PER_MS = 1_000_000.0

private const val CARRY_RESPONSE = 0.52f

private const val GLIDE_LINES = 9
private const val GLIDE_MIN_FRAMES = 50
private const val MAX_TRAIL_DP = 18f
private const val TRAIL_SECONDS = 0.11f
private const val TOW_SECONDS = 0.08f
private const val COME_BACK_MS = 2_200L

@Stable
private class LyricCarrier(
    private val list: LazyListState,
) {
    private var speed = 0f

    private var tow by mutableFloatStateOf(0f)

    private fun follow(dt: Float) {
        tow += (speed - tow) * (1f - exp(-dt / TOW_SECONDS))
    }

    suspend fun ease() {
        speed = 0f
        var last = withFrameNanos { it }
        while (abs(tow) > 2f) {
            val now = withFrameNanos { it }
            follow(((now - last) / 1e9f).coerceIn(0f, 0.05f))
            last = now
        }
        tow = 0f
    }

    private fun distanceTo(index: Int): Float {
        val rows = list.layoutInfo.visibleItemsInfo
        rows.firstOrNull { it.index == index }?.let { return it.offset.toFloat() }
        val near = (if (index < (rows.firstOrNull()?.index ?: 0)) rows.firstOrNull() else rows.lastOrNull()) ?: return 0f
        val typical = rows.sumOf { it.size }.toFloat() / rows.size
        return near.offset + (index - near.index) * typical
    }

    suspend fun place(index: Int) {
        speed = 0f
        tow = 0f
        list.scrollToItem(index)
    }

    suspend fun glideTo(index: Int) {
        try {
            val first = list.firstVisibleItemIndex
            if (abs(index - first) > GLIDE_LINES) {
                speed = 0f
                list.scrollToItem(if (index > first) index - 2 else index + 2)
            }
            list.scroll(MutatePriority.Default) {
                val omega = sqrt(MotionMath.stiffness(CARRY_RESPONSE))
                var last = withFrameNanos { it }
                var frames = 0
                while (true) {
                    val now = withFrameNanos { it }
                    val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f)
                    last = now
                    val away = distanceTo(index)
                    val pull = -speed + omega * away
                    val fade = exp(-omega * dt)
                    val left = (away + pull * dt) * fade
                    val wanted = away - left
                    speed = -(pull - omega * (away + pull * dt)) * fade
                    val moved = scrollBy(wanted)
                    if (abs(moved) < abs(wanted) * 0.5f) speed = 0f
                    follow(dt)
                    if (++frames > GLIDE_MIN_FRAMES && abs(left) < 0.5f && abs(speed) < 4f) break
                }
            }
            ease()
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
            ease()
        }
    }

    fun trail(
        index: Int,
        focus: Int,
        density: Float,
    ): Float {
        val behind = if (tow >= 0f) index - focus else focus - index
        return (tow * TRAIL_SECONDS * MotionMath.cascade(behind)).coerceIn(-MAX_TRAIL_DP * density, MAX_TRAIL_DP * density)
    }
}

@Composable
private fun rememberStillness(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

private val LineRoom = 10.dp
private val LineShape = RoundedCornerShape(12.dp)
private const val AWAY_SCALE = 0.98f
private const val BROWSING_ALPHA = 0.85f
private const val MAX_BLUR_DP = 2.4f
private const val ORIGINAL_ALPHA = 0.8f

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FlowLyricsPanel(
    lines: List<FlowLine>,
    isSynced: Boolean,
    trackKey: String,
    playhead: FlowPlayhead,
    isPlaying: Boolean,
    onSeekToLine: (Long) -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    topPadding: Dp = 40.dp,
    gutter: Dp = 24.dp,
    highlight: Color = Color.White,
) {
    val timeline = remember(lines) { LyricTimeline(lines) }
    val clock = rememberFlowClock(trackKey, playhead, isPlaying && active)
    val focus by remember(timeline, clock) { derivedStateOf { timeline.focusAt(clock.longValue) } }
    val list = rememberLazyListState()
    val carrier = remember(list) { LyricCarrier(list) }
    val cursor = remember(trackKey) { Animatable(Snapshot.withoutReadObservation { focus.toFloat() }) }
    val still = rememberStillness()

    var browsing by remember(trackKey) { mutableStateOf(false) }
    LaunchedEffect(list) {
        list.interactionSource.interactions.collect { if (it is DragInteraction.Start) browsing = true }
    }
    LaunchedEffect(browsing, list.isScrollInProgress, isPlaying) {
        if (!browsing || list.isScrollInProgress || !isPlaying) return@LaunchedEffect
        delay(COME_BACK_MS)
        browsing = false
    }
    val reading by animateFloatAsState(if (browsing || !isSynced) 1f else 0f, GamutMotion.drift, label = "lyrics-reading")

    LaunchedEffect(cursor, timeline, isSynced, still) {
        if (!isSynced) return@LaunchedEffect
        snapshotFlow { focus }.collect { target ->
            launch { if (still) cursor.snapTo(target.toFloat()) else cursor.animateTo(target.toFloat(), CursorSpring) }
        }
    }
    var placed by remember(trackKey, list) { mutableStateOf(false) }
    LaunchedEffect(timeline, carrier, active, isSynced, browsing, still) {
        if (!active || !isSynced || browsing) {
            carrier.ease()
            return@LaunchedEffect
        }
        snapshotFlow { list.layoutInfo.viewportSize.height }.first { it > 0 }
        snapshotFlow { focus }.collectLatest { target ->
            val index = target.coerceAtLeast(0)
            if (!placed || still) {
                carrier.place(index)
                placed = true
            } else {
                carrier.glideTo(index)
            }
        }
    }

    val font = rememberLyricsFont()
    val style =
        remember(font, isSynced) {
            TextStyle(
                fontFamily = font,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (isSynced) 34.sp else 30.sp,
                lineHeight = if (isSynced) 41.sp else 38.sp,
                color = Color.White,
            )
        }
    BoxWithConstraints(modifier) {
        val height = maxHeight
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().fadingEdges(0.08f).elasticColumn(),
            contentPadding =
                PaddingValues(
                    top = topPadding,
                    bottom = height * (if (isSynced) 0.8f else 0.25f),
                    start = gutter - LineRoom,
                    end = gutter - LineRoom,
                ),
        ) {
            itemsIndexed(lines) { index, line ->
                val cue = timeline.cues[index]
                if (line.isGap) {
                    BreakRow(line, cue, lines.getOrNull(index + 1)?.firstSoundMs ?: (line.timeMs + 4_000L), clock, highlight) {
                        onSeekToLine(line.timeMs)
                    }
                    return@itemsIndexed
                }
                val rtl = remember(line) { isRtl(line.text) }
                val press = remember { MutableInteractionSource() }
                val presence by remember(cue, clock, isSynced) {
                    derivedStateOf { if (isSynced) cue.presence(clock.longValue) else 1f }
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val depth = if (isSynced) abs(index - cursor.value) else 0f
                            val here = maxOf((1f - depth).coerceIn(0f, 1f), presence)
                            val away = blend(1f / (1f + 0.34f * depth), BROWSING_ALPHA, reading)
                            alpha = blend(away, 1f, here)
                            val size = blend(AWAY_SCALE, 1f, maxOf((1f - depth).coerceIn(0f, 1f), reading))
                            scaleX = size
                            scaleY = size
                            transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 0.5f)
                            translationY = if (isSynced) carrier.trail(index, focus, density) else 0f
                            renderEffect = softness((depth * 0.7f).coerceAtMost(MAX_BLUR_DP) * (1f - here) * (1f - reading) * density)
                        }.bounceOnPress(press, enabled = isSynced)
                        .focusRing(LineShape)
                        .combinedClickable(
                            interactionSource = press,
                            indication = null,
                            onLongClickLabel = "Share lyrics",
                            onLongClick = { LyricsShare.open(lines, index) },
                        ) {
                            if (isSynced) {
                                browsing = false
                                onSeekToLine(line.timeMs)
                            }
                        },
                ) {
                    val own = remember(style, line) { style.forLyric(line.text) }
                    if (isSynced) {
                        LyricInk(
                            line = line,
                            clock = clock,
                            style = own,
                            cue = cue,
                            lit = highlight,
                            lifts = !still,
                            room = LineRoom,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(line.text, style = own, modifier = Modifier.fillMaxWidth().padding(LineRoom))
                    }
                    line.original?.let {
                        OriginalLine(
                            line = it,
                            clock = clock,
                            cue = cue.takeIf { isSynced },
                            style = style.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
                            highlight = highlight,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = LineRoom).padding(bottom = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

private val CursorSpring = GamutMotion.springOf<Float>(response = 0.5f, threshold = 0.001f)

private fun blend(
    from: Float,
    to: Float,
    t: Float,
): Float = from + (to - from) * t

private fun softness(px: Float): BlurEffect? {
    val step = (px * 4f).roundToInt() / 4f
    return if (step < 0.5f || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) null else BlurEffect(step, step, TileMode.Decal)
}

@Composable
private fun OriginalLine(
    line: FlowLine,
    clock: LongState,
    cue: LineCue?,
    style: TextStyle,
    highlight: Color,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    synced: Boolean = cue != null,
    maxLines: Int = Int.MAX_VALUE,
    onLaidOut: (TextLayoutResult) -> Unit = {},
) {
    val own = remember(style, line, centered) { style.forLyric(line.text, centered) }
    val faded = modifier.graphicsLayer { alpha = ORIGINAL_ALPHA }
    if (synced) {
        LyricInk(line, clock, own, faded, cue = cue, lit = highlight, lifts = false, maxLines = maxLines, onLaidOut = onLaidOut)
    } else {
        Text(line.text, style = own, color = Color.White, maxLines = maxLines, overflow = TextOverflow.Ellipsis, modifier = faded)
    }
}

private const val BREAK_DOTS = 3
private val BreakDot = 12.dp
private val BreakDotGap = 6.dp
private const val BREAK_LEAVE_MS = 420f

@Composable
private fun BreakRow(
    line: FlowLine,
    cue: LineCue,
    untilMs: Long,
    clock: LongState,
    highlight: Color,
    onClick: () -> Unit,
) {
    val time by remember(line, cue, clock, untilMs) {
        derivedStateOf { clock.longValue.coerceIn(cue.focusMs - 1, untilMs + 1_500L) }
    }
    Box(
        Modifier
            .layout { measurable, constraints ->
                val open = (springAt(time - cue.focusMs, 0.5f) - springAt(time - (untilMs - 420L), 0.5f)).coerceIn(0f, 1f)
                val placeable = measurable.measure(constraints)
                layout(placeable.width, (placeable.height * open).roundToInt()) {
                    placeable.place(0, (placeable.height * (open - 1f) / 2f).roundToInt())
                }
            }.bounceClickable(onClick = onClick, focusShape = LineShape)
            .padding(LineRoom)
            .semantics { contentDescription = "Instrumental break" },
    ) {
        Canvas(Modifier.padding(vertical = 8.dp).size(width = BreakDot * 3f + BreakDotGap * 2f, height = BreakDot)) {
            val at = time
            val through = ((at - line.timeMs).toFloat() / (untilMs - line.timeMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
            val shown = ramp((at - cue.focusMs).toFloat(), 0f, 320f) * (1f - ramp((at - untilMs).toFloat(), -BREAK_LEAVE_MS, -120f))
            val radius = size.height / 2f
            repeat(BREAK_DOTS) { i ->
                drawCircle(
                    color = lerp(Color.White.copy(alpha = 0.28f), highlight, (through * BREAK_DOTS - i).coerceIn(0f, 1f)),
                    radius = radius * (0.8f + 0.2f * shown),
                    center = Offset(radius + i * (BreakDot + BreakDotGap).toPx(), radius),
                    alpha = shown,
                )
            }
        }
    }
}

private const val STAND_DOWN_MS = 900f

private val PlateSide = 8.dp
private val PlateEdge = 2.dp
private val PlateCorner = 8.dp

private val FITS = listOf(1f, 0.92f, 0.84f, 0.76f)

@Composable
private fun rememberFitting(
    text: String,
    style: TextStyle,
    rows: Int,
    width: Int,
): TextStyle {
    val measurer = rememberTextMeasurer()
    return remember(text, style, rows, width, measurer) {
        if (width <= 0) return@remember style
        val sizes = FITS.map { style.copy(fontSize = style.fontSize * it) }
        val space = Constraints(maxWidth = width)
        sizes.firstOrNull { !measurer.measure(text, it, maxLines = rows, constraints = space).didOverflowHeight } ?: sizes.last()
    }
}

private class TextReach {
    var main by mutableStateOf<TextLayoutResult?>(null)
    var under by mutableStateOf<TextLayoutResult?>(null)

    fun draw(
        scope: DrawScope,
        color: Color,
    ) = with(scope) {
        val rows = listOfNotNull(main, under).flatMap { l -> (0 until l.lineCount).map { l.getLineLeft(it) to l.getLineRight(it) } }
        if (rows.isEmpty()) return@with
        val left = rows.minOf { it.first }.coerceAtLeast(0f)
        val right = (rows.maxOf { it.second } + PlateSide.toPx() * 2f).coerceAtMost(size.width)
        drawRoundRect(color, Offset(left, 0f), Size((right - left).coerceAtLeast(0f), size.height), CornerRadius(PlateCorner.toPx()))
    }
}

@Composable
internal fun SoloLyric(
    lines: List<FlowLine>,
    trackKey: String,
    playhead: FlowPlayhead,
    isPlaying: Boolean,
    style: TextStyle,
    highlight: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 2,
    centered: Boolean = false,
    plate: Color? = null,
    restingAlpha: Float = 1f,
    breakMark: String? = null,
) {
    val timeline = remember(lines) { LyricTimeline(lines) }
    val clock = rememberFlowClock(trackKey, playhead, isPlaying)
    val index by remember(timeline, clock) { derivedStateOf { timeline.soloAt(clock.longValue) } }
    var room by remember { mutableIntStateOf(0) }
    val sides = if (plate != null) with(LocalDensity.current) { (PlateSide * 2).roundToPx() } else 0
    AnimatedContent(
        targetState = index,
        modifier = modifier.fillMaxWidth().onSizeChanged { room = it.width },
        contentAlignment = if (centered) Alignment.Center else Alignment.BottomStart,
        transitionSpec = {
            val way = if (targetState >= initialState) 1 else -1
            (slideInVertically(SoloSlide) { way * it / 3 } + fadeIn(tween(130)))
                .togetherWith(slideOutVertically(SoloSlide) { -way * it / 3 } + fadeOut(tween(150)))
                .using(SizeTransform(clip = false) { _, _ -> SoloSize })
        },
        label = "solo-lyric",
    ) { shown ->
        val line = lines.getOrNull(shown)
        if (line == null || line.isGap) {
            Text(
                text = breakMark.orEmpty(),
                style = style.forLyric("", centered),
                color = Color.White.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
            )
            return@AnimatedContent
        }
        val doneMs = line.lastSoundMs ?: Long.MAX_VALUE / 4
        val staying by remember(line, clock) {
            derivedStateOf { 1f - ramp((clock.longValue - doneMs).toFloat(), STAND_DOWN_MS, STAND_DOWN_MS * 1.6f) }
        }
        val reach = remember(line) { TextReach() }
        val rows = if (line.original != null) 1 else maxLines
        val own = remember(style, line, centered) { style.forLyric(line.text, centered).copy(lineBreak = LineBreak.Heading) }
        Column(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = restingAlpha * staying }
                .then(
                    if (plate != null) {
                        Modifier.drawBehind { reach.draw(this, plate) }.padding(horizontal = PlateSide, vertical = PlateEdge)
                    } else {
                        Modifier
                    },
                ),
        ) {
            LyricInk(
                line = line,
                clock = clock,
                style = rememberFitting(line.text, own, rows, room - sides),
                lit = highlight,
                waiting = Color.White.copy(alpha = 0.55f),
                lifts = false,
                maxLines = rows,
                onLaidOut = { reach.main = it },
                modifier = Modifier.fillMaxWidth(),
            )
            line.original?.let {
                OriginalLine(
                    line = it,
                    clock = clock,
                    cue = null,
                    synced = true,
                    style = style.copy(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
                    highlight = highlight,
                    centered = centered,
                    maxLines = 1,
                    onLaidOut = { reach.under = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private val SoloSlide = GamutMotion.springOf(response = 0.42f, threshold = IntOffset.VisibilityThreshold)
private val SoloSize = GamutMotion.springOf(response = 0.36f, threshold = IntSize.VisibilityThreshold)

internal val StripRow = 20.sp

@Composable
internal fun FlowLyricStrip(
    lines: List<FlowLine>,
    trackKey: String,
    playhead: FlowPlayhead,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    centered: Boolean = false,
    highlight: Color = Color.White,
) {
    val onVideo = LocalLyricsOnVideo.current
    val style =
        MaterialTheme.typography.titleMedium.copy(
            fontFamily = rememberLyricsFont(),
            lineHeight = StripRow,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            color = Color.White,
        )
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .bounceClickable(onClick = onClick, focusShape = RoundedCornerShape(8.dp))
            .padding(vertical = 4.dp),
    ) {
        SoloLyric(
            lines = lines,
            trackKey = trackKey,
            playhead = playhead,
            isPlaying = isPlaying,
            style = style,
            highlight = highlight,
            maxLines = maxLines,
            centered = centered,
            plate = if (onVideo) Color.Black.copy(alpha = 0.45f) else null,
            restingAlpha = if (onVideo) 1f else 0.88f,
            breakMark = "\u266A",
        )
    }
}
