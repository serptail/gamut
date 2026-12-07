package com.gamut.core.designsystem

import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class NoticeKind { Info, Success, Warning, Error, Loading }

@Immutable
data class Notice(
    val id: Long,
    val message: String,
    val kind: NoticeKind,
    val durationMs: Long,
    val key: Any,
    val detail: String? = null,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val count: Int = 1,
    val revision: Int = 0,
)

@Stable
class Notifier {
    var current by mutableStateOf<Notice?>(null)
        private set

    private val lock = Any()
    private var counter = 0L

    fun show(
        message: String,
        kind: NoticeKind = NoticeKind.Info,
        durationMs: Long = DEFAULT_DURATION_MS,
        key: Any = kind to message,
        detail: String? = null,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ): Long {
        val text = message.trim().take(MAX_MESSAGE_CHARS)
        if (text.isEmpty()) return NO_ID
        val sub = detail?.trim()?.take(MAX_DETAIL_CHARS)?.takeIf { it.isNotEmpty() }
        val label = actionLabel?.trim()?.take(MAX_ACTION_CHARS)?.takeIf { it.isNotEmpty() && onAction != null }
        val wanted = if (label != null && durationMs == DEFAULT_DURATION_MS) ACTION_DURATION_MS else durationMs
        val duration = if (wanted <= 0L) DEFAULT_DURATION_MS else wanted.coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)
        return synchronized(lock) {
            val c = current
            if (c != null && c.key == key && kind != NoticeKind.Loading) {
                val n =
                    c.copy(
                        message = text,
                        detail = sub,
                        actionLabel = label,
                        onAction = onAction,
                        durationMs = duration,
                        count = (c.count + 1).coerceAtMost(MAX_COUNT),
                        revision = c.revision + 1,
                    )
                current = n
                n.id
            } else {
                val n = Notice(++counter, text, kind, duration, key, sub, label, onAction)
                current = n
                n.id
            }
        }
    }

    fun info(
        message: String,
        detail: String? = null,
    ) = show(message, NoticeKind.Info, detail = detail)

    fun success(
        message: String,
        detail: String? = null,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) = show(message, NoticeKind.Success, detail = detail, actionLabel = actionLabel, onAction = onAction)

    fun warning(
        message: String,
        detail: String? = null,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) = show(message, NoticeKind.Warning, 2800L, detail = detail, actionLabel = actionLabel, onAction = onAction)

    fun error(
        message: String,
        detail: String? = null,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) = show(message, NoticeKind.Error, 3200L, detail = detail, actionLabel = actionLabel, onAction = onAction)

    fun loading(
        message: String,
        timeoutMs: Long = LOADING_TIMEOUT_MS,
    ): Long = show(message, NoticeKind.Loading, timeoutMs, key = "loading")

    fun update(
        id: Long,
        message: String,
        detail: String? = null,
    ) {
        val text = message.trim().take(MAX_MESSAGE_CHARS)
        if (text.isEmpty()) return
        synchronized(lock) {
            val c = current ?: return
            if (c.id == id) current = c.copy(message = text, detail = detail?.trim()?.take(MAX_DETAIL_CHARS)?.takeIf { it.isNotEmpty() })
        }
    }

    fun dismiss(id: Long? = null) {
        synchronized(lock) {
            val c = current ?: return
            if (id == null || c.id == id) current = null
        }
    }

    companion object {
        const val NO_ID = -1L
        const val DEFAULT_DURATION_MS = 2200L
        const val ACTION_DURATION_MS = 4500L
        const val MIN_DURATION_MS = 1200L
        const val MAX_DURATION_MS = 20_000L
        const val LOADING_TIMEOUT_MS = 15_000L
        private const val MAX_MESSAGE_CHARS = 200
        private const val MAX_DETAIL_CHARS = 140
        private const val MAX_ACTION_CHARS = 16
        private const val MAX_COUNT = 99
    }
}

val LocalNotifier = staticCompositionLocalOf { Notifier() }

@Composable
fun rememberNotifier(): Notifier = remember { Notifier() }

private const val EXIT_MS = 130
private const val MIN_VISIBLE_MS = 450L

private val SuccessAccent = Color(0xFF34D399)
private val WarningAccent = Color(0xFFFFB84D)
private val ErrorAccent = Color(0xFFFF6B6B)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoticeHost(
    modifier: Modifier = Modifier,
    notifier: Notifier = LocalNotifier.current,
) {
    var shown by remember(notifier) { mutableStateOf<Notice?>(null) }
    val hide = remember(notifier) { Animatable(1f) }
    val dragX = remember(notifier) { Animatable(0f) }
    val dragY = remember(notifier) { Animatable(0f) }
    val pulse = remember(notifier) { Animatable(1f) }
    var dragging by remember(notifier) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val dismissUpPx = with(density) { 36.dp.toPx() }
    val dismissSidePx = with(density) { 96.dp.toPx() }

    suspend fun resetDrag() {
        dragX.snapTo(0f)
        dragY.snapTo(0f)
    }

    LaunchedEffect(notifier) {
        val enter = spring<Float>(dampingRatio = 0.72f, stiffness = 800f)
        val exit = tween<Float>(EXIT_MS, easing = FastOutLinearInEasing)
        var shownAt = 0L
        snapshotFlow { notifier.current }.collectLatest { target ->
            val onScreen = shown
            when {
                target == null -> {
                    if (onScreen != null) hide.animateTo(1f, exit)
                    shown = null
                    resetDrag()
                }

                onScreen == null -> {
                    resetDrag()
                    hide.snapTo(1f)
                    shown = target
                    shownAt = SystemClock.elapsedRealtime()
                    hide.animateTo(0f, enter)
                }

                onScreen.key == target.key -> {
                    shown = target
                    if (hide.value > 0.001f) hide.animateTo(0f, enter)
                }

                else -> {
                    val wait = MIN_VISIBLE_MS - (SystemClock.elapsedRealtime() - shownAt)
                    if (wait > 0L) delay(wait)
                    hide.animateTo(1f, exit)
                    resetDrag()
                    shown = target
                    shownAt = SystemClock.elapsedRealtime()
                    hide.animateTo(0f, enter)
                }
            }
        }
    }

    val shownId = shown?.id
    val shownRevision = shown?.revision
    LaunchedEffect(shownId, shownRevision) {
        val n = shown ?: return@LaunchedEffect
        if (n.kind == NoticeKind.Error || n.kind == NoticeKind.Warning) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        if (n.revision > 0) {
            pulse.snapTo(1.04f)
            pulse.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 700f))
        }
        var left = n.durationMs
        var last = SystemClock.elapsedRealtime()
        while (left > 0L) {
            delay(32)
            val now = SystemClock.elapsedRealtime()
            if (!dragging) left -= now - last
            last = now
        }
        notifier.dismiss(n.id)
    }

    val n = shown ?: return
    val raw = remember { floatArrayOf(0f, 0f) }

    fun settle() {
        dragging = false
        val x = dragX.value
        val y = dragY.value
        scope.launch {
            when {
                y < -dismissUpPx -> notifier.dismiss(n.id)

                abs(x) > dismissSidePx -> {
                    dragX.animateTo(if (x > 0f) 700f else -700f, tween(120))
                    notifier.dismiss(n.id)
                }

                else -> {
                    launch { dragX.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 600f)) }
                    dragY.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 600f))
                }
            }
        }
        raw[0] = 0f
        raw[1] = 0f
    }

    Box(
        modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints)
                layout(p.width, p.height) {
                    p.place(0, (-hide.value * p.height).roundToInt())
                }
            }.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout))
            .padding(top = 8.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        NoticePill(
            notice = n,
            onTap = { notifier.dismiss(n.id) },
            onAction = {
                n.onAction?.invoke()
                notifier.dismiss(n.id)
            },
            modifier =
                Modifier
                    .graphicsLayer {
                        translationX = dragX.value
                        translationY = dragY.value
                        val s = pulse.value
                        scaleX = s
                        scaleY = s
                        alpha = (1f - abs(dragX.value) / (dismissSidePx * 3f)).coerceIn(0.3f, 1f)
                    }.pointerInput(n.id) {
                        detectDragGestures(
                            onDragStart = {
                                dragging = true
                                raw[0] = dragX.value
                                raw[1] = dragY.value
                                scope.launch {
                                    dragX.stop()
                                    dragY.stop()
                                }
                            },
                            onDragEnd = { settle() },
                            onDragCancel = { settle() },
                            onDrag = { change, amount ->
                                change.consume()
                                raw[0] += amount.x
                                raw[1] += amount.y
                                val vy = if (raw[1] > 0f) raw[1] * 0.2f else raw[1]
                                scope.launch {
                                    dragX.snapTo(raw[0])
                                    dragY.snapTo(vy)
                                }
                            },
                        )
                    },
        )
    }
}

@Composable
private fun NoticePill(
    notice: Notice,
    onTap: () -> Unit,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(26.dp)
    val tone = if (LocalCoverPalette.current.isLight) AcrylicTone.Light else AcrylicTone.Dark
    val accent =
        when (notice.kind) {
            NoticeKind.Success -> SuccessAccent
            NoticeKind.Warning -> WarningAccent
            NoticeKind.Error -> ErrorAccent
            NoticeKind.Info, NoticeKind.Loading -> ink()
        }
    val polite = if (notice.kind == NoticeKind.Error) LiveRegionMode.Assertive else LiveRegionMode.Polite
    Row(
        modifier
            .widthIn(min = 120.dp, max = 380.dp)
            .pressScale(onClick = onTap, scaleDown = 0.98f, haptics = false, focusCorner = 26.dp)
            .clip(shape)
            .acrylicFill(AcrylicMaterials.Thick, tone)
            .border(1.dp, ink(0.10f), shape)
            .semantics { liveRegion = polite }
            .padding(start = 14.dp, end = if (notice.actionLabel != null) 8.dp else 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            when (notice.kind) {
                NoticeKind.Loading -> CircularProgressIndicator(color = ink(), strokeWidth = 1.5.dp, modifier = Modifier.size(16.dp))
                NoticeKind.Success -> Icon(SuccessTick, null, tint = accent, modifier = Modifier.size(18.dp))
                NoticeKind.Error -> Icon(ErrorTick, null, tint = accent, modifier = Modifier.size(18.dp))
                NoticeKind.Warning, NoticeKind.Info -> Icon(AlertTick, null, tint = accent, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f, fill = false)) {
            Crossfade(notice.message, animationSpec = tween(120), label = "notice-text") { text ->
                Text(
                    text,
                    color = ink(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (notice.detail != null) {
                Text(
                    notice.detail,
                    color = ink(0.62f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (notice.count > 1) {
            Spacer(Modifier.width(8.dp))
            Text(
                "\u00D7${notice.count}",
                color = ink(0.7f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .background(ink(0.10f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        if (notice.actionLabel != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                notice.actionLabel,
                color = if (notice.kind == NoticeKind.Info || notice.kind == NoticeKind.Loading) ink() else accent,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier =
                    Modifier
                        .pressScale(onClick = onAction, scaleDown = 0.94f, haptics = false, focusCorner = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ink(0.08f))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
}
