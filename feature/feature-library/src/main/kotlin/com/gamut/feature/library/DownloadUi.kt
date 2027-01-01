package com.gamut.feature.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.bold.ArrowCircleDown
import com.adamglin.phosphoricons.fill.CheckCircle
import com.gamut.core.designsystem.collectIsPulsedAsState
import com.gamut.core.designsystem.focusRing
import com.gamut.core.designsystem.ink
import com.gamut.core.designsystem.pressScale
import com.gamut.feature.resolver.DownloadStage
import com.gamut.feature.resolver.DownloadState
import com.gamut.feature.resolver.describe
import com.gamut.feature.resolver.formatSpeed

private val FailureColor = Color(0xFFFF6B6B)

enum class PlaylistDownloadStatus { Idle, Active, Done }

data class PlaylistDownloadUi(
    val status: PlaylistDownloadStatus = PlaylistDownloadStatus.Idle,
    val progress: Float = 0f,
    val done: Int = 0,
    val total: Int = 0,
    val failed: Int = 0,
    val waiting: Int = 0,
    val bytesPerSec: Long = 0L,
) {
    val percent: Int get() = (progress.coerceIn(0f, 1f) * 100).toInt()
}

fun playlistDownloadUi(
    isrcs: List<String>,
    states: Map<String, DownloadState>,
): PlaylistDownloadUi {
    if (isrcs.isEmpty()) return PlaylistDownloadUi()
    var done = 0
    var busy = false
    var fraction = 0f
    var failed = 0
    var waiting = 0
    var speed = 0L
    isrcs.forEach { isrc ->
        when (val state = states[isrc]) {
            DownloadState.Done -> {
                done++
                fraction += 1f
            }

            is DownloadState.Active -> {
                busy = true
                fraction += state.progress
                speed += state.bytesPerSec
            }

            DownloadState.Queued -> {
                busy = true
                waiting++
            }

            is DownloadState.Failed -> {
                failed++
            }

            else -> {
                Unit
            }
        }
    }
    val status =
        when {
            busy -> PlaylistDownloadStatus.Active
            done == isrcs.size -> PlaylistDownloadStatus.Done
            else -> PlaylistDownloadStatus.Idle
        }
    return PlaylistDownloadUi(status, fraction / isrcs.size, done, isrcs.size, failed, waiting, speed)
}

private val GlyphSize = 28.dp
private val PillShape = RoundedCornerShape(percent = 50)
private val PanelShape = RoundedCornerShape(18.dp)

private const val TabularFigures = "tnum"

private const val RingTrackAlpha = 0.16f

@Composable
private fun DownloadRing(
    progress: Float?,
    color: Color,
    diameter: Dp,
    stroke: Dp,
    modifier: Modifier = Modifier,
    trackColor: Color = color.copy(alpha = RingTrackAlpha),
    content: @Composable BoxScope.() -> Unit = {},
) {
    val shown by animateFloatAsState(progress?.coerceIn(0f, 1f) ?: 0f, tween(260, easing = LinearEasing), label = "ringProgress")
    val spin = if (progress == null) rememberInfiniteTransition(label = "ringSpin") else null
    val angle = spin?.animateFloat(0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "ringAngle")?.value ?: 0f
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = stroke.toPx()
            val topLeft = Offset(width / 2f, width / 2f)
            val arc = Size(this.size.width - width, this.size.height - width)
            drawArc(trackColor, 0f, 360f, false, topLeft, arc, style = Stroke(width))
            if (progress == null) {
                drawArc(color, angle - 90f, 96f, false, topLeft, arc, style = Stroke(width, cap = StrokeCap.Round))
            } else if (shown > 0f) {
                drawArc(color, -90f, 360f * shown, false, topLeft, arc, style = Stroke(width, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

@Composable
private fun StopMark(
    color: Color,
    size: Dp,
) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(color))
}

@Composable
private fun BreathingDot(
    color: Color,
    size: Dp = 6.dp,
) {
    val transition = rememberInfiniteTransition(label = "breath")
    val alpha by transition.animateFloat(0.25f, 0.9f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "breathAlpha")
    Box(Modifier.size(size).graphicsLayer { this.alpha = alpha }.clip(CircleShape).background(color))
}

@Composable
fun DownloadButton(
    ui: PlaylistDownloadUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    tint: Color = ink(0.85f),
    accent: Color = ink(),
    glyphSize: Dp = GlyphSize,
    idleIcon: ImageVector = PhosphorIcons.Bold.ArrowCircleDown,
    doneIcon: ImageVector = PhosphorIcons.Fill.CheckCircle,
) {
    val interaction = remember { MutableInteractionSource() }
    val pulsed by interaction.collectIsPulsedAsState()
    val press by animateFloatAsState(if (pulsed) 0.976f else 1f, tween(120), label = "downloadPress")
    var watched by remember { mutableStateOf(false) }
    LaunchedEffect(ui.status) { if (ui.status == PlaylistDownloadStatus.Active) watched = true }
    val active = ui.status == PlaylistDownloadStatus.Active
    val plate by animateColorAsState(if (active) tint.copy(alpha = 0.09f) else Color.Transparent, tween(220), label = "downloadPlate")
    val label =
        when (ui.status) {
            PlaylistDownloadStatus.Idle -> "Download playlist"
            PlaylistDownloadStatus.Active -> "Downloading ${ui.done} of ${ui.total}, ${ui.percent} percent. Tap to stop"
            PlaylistDownloadStatus.Done -> "Downloaded"
        }

    Box(
        modifier
            .animateContentSize(tween(220))
            .height(size)
            .widthIn(min = size)
            .graphicsLayer {
                scaleX = press
                scaleY = press
            }.clip(PillShape)
            .background(plate)
            .semantics { contentDescription = label }
            .focusRing(PillShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(ui.status, animationSpec = tween(200), label = "downloadStatus") { status ->
            when (status) {
                PlaylistDownloadStatus.Idle -> {
                    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
                        Icon(
                            idleIcon,
                            "Download playlist",
                            tint = if (ui.failed > 0) FailureColor else tint,
                            modifier = Modifier.size(glyphSize),
                        )
                    }
                }

                PlaylistDownloadStatus.Active -> {
                    val ring = glyphSize - 6.dp
                    Row(
                        Modifier.padding(start = 10.dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DownloadRing(ui.progress.takeIf { it > 0f }, accent, ring, 2.5.dp) { StopMark(accent, ring * 0.32f) }
                        Text(
                            "${ui.percent}%",
                            style =
                                MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = TabularFigures,
                                ),
                            color = accent,
                            maxLines = 1,
                        )
                    }
                }

                PlaylistDownloadStatus.Done -> {
                    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
                        CheckCirclePop(animate = watched, color = accent, size = glyphSize, icon = doneIcon)
                    }
                }
            }
        }
    }
}

private enum class Kind { Idle, Queued, Preparing, Downloading, Finishing, Done, Failed }

@Composable
fun TrackDownloadButton(
    state: DownloadState?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    glyph: Dp = 24.dp,
    tint: Color = ink(0.7f),
    accent: Color = ink(),
) {
    var watched by remember { mutableStateOf(false) }
    LaunchedEffect(state is DownloadState.Active) { if (state is DownloadState.Active) watched = true }
    val kind =
        when (state) {
            null -> Kind.Idle
            DownloadState.Queued -> Kind.Queued
            is DownloadState.Active ->
                when (state.stage) {
                    DownloadStage.Preparing -> Kind.Preparing
                    DownloadStage.Downloading -> Kind.Downloading
                    DownloadStage.Finishing -> Kind.Finishing
                }
            DownloadState.Done -> Kind.Done
            is DownloadState.Failed -> Kind.Failed
        }
    val percent = ((state as? DownloadState.Active)?.progress ?: 0f).coerceIn(0f, 1f)
    val description =
        when (kind) {
            Kind.Idle -> "Download"
            Kind.Queued -> "Queued. Tap to cancel"
            Kind.Preparing -> "Preparing download. Tap to cancel"
            Kind.Downloading -> "Downloading, ${(percent * 100).toInt()} percent. Tap to cancel"
            Kind.Finishing -> "Saving. Tap to cancel"
            Kind.Done -> "Downloaded"
            Kind.Failed -> "Download failed. Tap to retry"
        }
    Box(
        modifier
            .size(size)
            .semantics { contentDescription = description }
            .pressScale(
                onClick =
                    when (kind) {
                        Kind.Idle, Kind.Failed -> onDownload
                        Kind.Queued, Kind.Preparing, Kind.Downloading, Kind.Finishing -> onCancel
                        Kind.Done -> onDone
                    },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(kind, modifier = Modifier.size(glyph), animationSpec = tween(180), label = "trackDownload") { shown ->
            Box(Modifier.size(glyph), contentAlignment = Alignment.Center) {
                when (shown) {
                    Kind.Idle -> Icon(PhosphorIcons.Bold.ArrowCircleDown, null, tint = tint, modifier = Modifier.size(glyph))

                    Kind.Failed -> Icon(PhosphorIcons.Bold.ArrowCircleDown, null, tint = FailureColor, modifier = Modifier.size(glyph))

                    Kind.Queued ->
                        DownloadRing(0f, tint, glyph - 2.dp, 2.dp, trackColor = tint.copy(alpha = 0.4f)) {
                            BreathingDot(tint)
                        }

                    Kind.Preparing -> DownloadRing(null, accent, glyph - 2.dp, 2.dp) { StopMark(accent, glyph * 0.3f) }

                    Kind.Downloading -> DownloadRing(percent, accent, glyph - 2.dp, 2.dp) { StopMark(accent, glyph * 0.3f) }

                    Kind.Finishing -> DownloadRing(null, accent, glyph - 2.dp, 2.dp) { StopMark(accent, glyph * 0.3f) }

                    Kind.Done -> CheckCirclePop(animate = watched, color = accent, size = glyph)
                }
            }
        }
    }
}

@Composable
fun TrackDownloadStatus(
    state: DownloadState?,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = ink(),
) {
    if (state == null) return
    val description =
        when (state) {
            DownloadState.Queued -> "Waiting to download. Tap to cancel"
            is DownloadState.Active -> "Downloading, ${(state.progress.coerceIn(0f, 1f) * 100).toInt()} percent. Tap to cancel"
            DownloadState.Done -> "Downloaded"
            is DownloadState.Failed -> "Download failed. Tap to retry"
        }
    Box(
        modifier
            .size(32.dp)
            .semantics { contentDescription = description }
            .pressScale(
                onClick =
                    when (state) {
                        DownloadState.Done -> onDone
                        is DownloadState.Failed -> onRetry
                        else -> onCancel
                    },
                scaleDown = 0.9f,
                haptics = false,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            DownloadState.Queued -> DownloadRing(0f, ink(0.5f), 16.dp, 1.75.dp, trackColor = ink(0.3f))

            is DownloadState.Active -> {
                val determinate = state.stage == DownloadStage.Downloading && state.progress > 0f
                DownloadRing(if (determinate) state.progress else null, accent, 18.dp, 2.dp, trackColor = ink(0.12f))
            }

            DownloadState.Done -> Icon(PhosphorIcons.Fill.CheckCircle, null, tint = ink(0.4f), modifier = Modifier.size(15.dp))

            is DownloadState.Failed -> Icon(PhosphorIcons.Bold.ArrowCircleDown, null, tint = FailureColor, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
fun DownloadProgressLine(
    state: DownloadState?,
    modifier: Modifier = Modifier,
    color: Color = ink(),
) {
    val visible = state is DownloadState.Queued || state is DownloadState.Active || state is DownloadState.Failed
    var last by remember { mutableStateOf(state) }
    if (visible) last = state
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(160)) + expandVertically(tween(200)),
        exit = fadeOut(tween(220)) + shrinkVertically(tween(260)),
    ) {
        val shown = last
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val failed = shown is DownloadState.Failed
            val bar = if (failed) FailureColor else color
            when (shown) {
                is DownloadState.Active ->
                    if (shown.stage == DownloadStage.Downloading) {
                        TrackBar(shown.progress, bar, height = 3.dp)
                    } else {
                        IndeterminateBar(bar, height = 3.dp)
                    }

                is DownloadState.Failed -> TrackBar(1f, bar.copy(alpha = 0.5f), height = 3.dp)

                else -> IndeterminateBar(bar, height = 3.dp)
            }
            val muted = if (failed) FailureColor else ink(0.55f)
            val text =
                buildAnnotatedString {
                    when (shown) {
                        is DownloadState.Active ->
                            if (shown.stage == DownloadStage.Downloading) {
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = ink(0.85f))) {
                                    append("${(shown.progress.coerceIn(0f, 1f) * 100).toInt()}%")
                                }
                                append("  \u00b7  ${shown.describe()}")
                            } else {
                                append(shown.describe())
                            }

                        is DownloadState.Failed -> append("Failed \u00b7 ${shown.message.take(48)} \u00b7 tap to retry")

                        else -> append("Waiting in queue")
                    }
                }
            Text(
                text,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularFigures),
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PlaylistDownloadPanel(
    ui: PlaylistDownloadUi,
    modifier: Modifier = Modifier,
    color: Color = ink(),
) {
    val visible = ui.status == PlaylistDownloadStatus.Active || (ui.failed > 0 && ui.status != PlaylistDownloadStatus.Done)
    var last by remember { mutableStateOf(ui) }
    if (visible) last = ui
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(160)) + expandVertically(tween(220)),
        exit = fadeOut(tween(200)) + shrinkVertically(tween(240)),
    ) {
        val shown = last
        val active = shown.status == PlaylistDownloadStatus.Active
        val barColor = if (active) color else FailureColor
        Column(
            Modifier
                .fillMaxWidth()
                .clip(PanelShape)
                .background(color.copy(alpha = 0.06f))
                .border(1.dp, color.copy(alpha = 0.08f), PanelShape)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (active) "Downloading" else "Download paused",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (active) "${minOf(shown.done + 1, shown.total)} of ${shown.total} songs" else "${shown.done} of ${shown.total} songs saved",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TabularFigures),
                        color = ink(0.6f),
                        maxLines = 1,
                    )
                }
                Text(
                    "${shown.percent}%",
                    style =
                        MaterialTheme.typography.titleLarge.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = TabularFigures,
                        ),
                    color = color,
                    maxLines = 1,
                )
            }
            TrackBar(shown.progress, barColor, height = 4.dp)
            val line =
                buildList {
                    if (active && shown.bytesPerSec > 0) add(formatSpeed(shown.bytesPerSec))
                    if (shown.waiting > 0) add("${shown.waiting} waiting")
                    if (shown.failed > 0) add("${shown.failed} failed")
                }.joinToString("  \u00b7  ")
            if (line.isNotEmpty()) {
                Text(
                    line,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TabularFigures),
                    color = if (shown.failed > 0 && !active) FailureColor else ink(0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TrackBar(
    progress: Float,
    color: Color,
    height: Dp = 4.dp,
) {
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), tween(240, easing = LinearEasing), label = "barProgress")
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(color.copy(alpha = RingTrackAlpha)),
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(shown).clip(CircleShape).background(color))
    }
}

@Composable
private fun IndeterminateBar(
    color: Color,
    height: Dp = 4.dp,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(color.copy(alpha = RingTrackAlpha)),
    ) {
        IndeterminateSweep(color, Modifier.fillMaxSize())
    }
}

@Composable
private fun IndeterminateSweep(
    color: Color,
    modifier: Modifier,
) {
    val transition = rememberInfiniteTransition(label = "sweep")
    val phase by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "sweepPhase")
    Canvas(modifier) {
        val segment = size.width * 0.35f
        val x = -segment + phase * (size.width + segment)
        clipRect {
            drawRoundRect(color, Offset(x, 0f), Size(segment, size.height), CornerRadius(size.height / 2f))
        }
    }
}

@Composable
private fun CheckCirclePop(
    animate: Boolean,
    color: Color,
    size: Dp,
    icon: ImageVector = PhosphorIcons.Fill.CheckCircle,
) {
    val scale = remember { Animatable(if (animate) 0.35f else 1f) }
    LaunchedEffect(animate) {
        if (animate) scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
    }
    Icon(
        icon,
        "Downloaded",
        tint = color,
        modifier =
            Modifier.size(size).graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
    )
}

@Composable
fun AvailableOfflineLine(
    modifier: Modifier = Modifier,
    color: Color = ink(0.6f),
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(PhosphorIcons.Fill.CheckCircle, null, tint = color, modifier = Modifier.size(13.dp))
        Text(
            "Available offline",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(start = 5.dp),
        )
    }
}
