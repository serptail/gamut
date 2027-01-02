package com.gamut.feature.playerui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.gamut.core.designsystem.ExplicitMark
import com.gamut.core.designsystem.GamutMotion
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.LocalCoverPalette
import com.gamut.core.designsystem.SheetCover
import com.gamut.core.designsystem.SheetEmpty
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.bounceClickable
import com.gamut.core.designsystem.gliding
import com.gamut.core.designsystem.ink
import com.gamut.core.model.QueueState
import com.gamut.core.model.Track

private const val MAX_AUTOSCROLL_PX = 14f

private class QueueEntry(
    val key: String,
    val track: Track,
    val isCurrent: Boolean,
)

private fun entriesOf(queue: QueueState): List<QueueEntry> {
    val seen = HashMap<String, Int>()
    return queue.tracks.mapIndexed { index, track ->
        val copies = seen[track.isrc] ?: 0
        seen[track.isrc] = copies + 1
        QueueEntry("${track.isrc}#$copies", track, index == queue.currentIndex)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QueueSheet(
    queue: QueueState,
    @Suppress("UNUSED_PARAMETER") accent: Color,
    onDismiss: () -> Unit,
    onPlay: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = queue.currentIndex.coerceAtLeast(0))

    val draft = remember { mutableStateListOf<QueueEntry>().apply { addAll(entriesOf(queue)) } }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragFrom by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var dragDirection by remember { mutableIntStateOf(0) }

    LaunchedEffect(queue) {
        if (draggingKey == null) {
            draft.clear()
            draft.addAll(entriesOf(queue))
        }
    }

    fun draggedItem(): LazyListItemInfo? {
        val key = draggingKey ?: return null
        val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
        return if (item.index == draft.indexOfFirst { it.key == key }) item else null
    }

    fun clampOffset(raw: Float): Float {
        val item = draggedItem() ?: return raw
        val info = listState.layoutInfo
        val min = (info.viewportStartOffset - item.offset).toFloat()
        val max = (info.viewportEndOffset - item.size - item.offset).toFloat()
        return if (max < min) raw else raw.coerceIn(min, max)
    }

    fun swapIfNeeded() {
        val current = draggedItem() ?: return
        val key = draggingKey ?: return
        val info = listState.layoutInfo.visibleItemsInfo
        val from = current.index
        val middle = current.offset + current.size / 2f + dragOffset
        val target = info.firstOrNull { it.key != key && middle >= it.offset && middle < it.offset + it.size } ?: return
        val to = draft.indexOfFirst { it.key == target.key }
        if (to < 0) return
        val firstIndex = listState.firstVisibleItemIndex
        val firstOffset = listState.firstVisibleItemScrollOffset
        draft.add(to, draft.removeAt(from))
        listState.requestScrollToItem(firstIndex, firstOffset)
        dragOffset += (current.offset - target.offset)
    }

    LaunchedEffect(draggingKey) {
        if (draggingKey == null) return@LaunchedEffect
        while (draggingKey != null) {
            val current = draggedItem()
            if (current != null && dragDirection != 0) {
                val info = listState.layoutInfo
                val top = current.offset + dragOffset
                val gapTop = top - info.viewportStartOffset
                val gapBottom = info.viewportEndOffset - (top + current.size)
                val zone = current.size * 0.75f
                val speed =
                    when {
                        dragDirection < 0 && gapTop < zone -> -MAX_AUTOSCROLL_PX * ((zone - gapTop) / zone).coerceIn(0f, 1f)
                        dragDirection > 0 && gapBottom < zone -> MAX_AUTOSCROLL_PX * ((zone - gapBottom) / zone).coerceIn(0f, 1f)
                        else -> 0f
                    }
                if (speed != 0f) {
                    dragOffset += listState.scrollBy(speed)
                }
            }
            swapIfNeeded()
            withFrameNanos { }
        }
    }

    GamutSheet(onDismiss = onDismiss) {
        SheetHeader(
            title = "Up next",
            subtitle =
                if (queue.tracks.isEmpty()) {
                    null
                } else {
                    val n = queue.tracks.size
                    (if (n == 1) "1 song" else "$n songs") + " \u00B7 drag the handle to reorder"
                },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        if (queue.tracks.isEmpty()) {
            SheetEmpty(
                icon = TablerIcons.Playlist,
                title = "The queue is empty",
                body = "Songs you play next or add to the queue show up here.",
                modifier = Modifier.navigationBarsPadding(),
            )
            return@GamutSheet
        }
        LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 32.dp)) {
            itemsIndexed(draft, key = { _, entry -> entry.key }) { index, entry ->
                val dragging = draggingKey == entry.key
                QueueRow(
                    entry = entry,
                    dragging = dragging,
                    modifier =
                        if (dragging) {
                            Modifier.zIndex(1f).graphicsLayer { translationY = dragOffset }
                        } else {
                            gliding()
                        },
                    onPlay = { onPlay(index) },
                    onRemove = { onRemove(index) },
                    onDragStart = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        dragOffset = 0f
                        dragDirection = 0
                        dragFrom = index
                        draggingKey = entry.key
                    },
                    onDrag = { dy ->
                        if (dy != 0f) dragDirection = if (dy < 0f) -1 else 1
                        dragOffset = clampOffset(dragOffset + dy)
                        swapIfNeeded()
                    },
                    onDragEnd = {
                        val key = draggingKey
                        val to = if (key == null) -1 else draft.indexOfFirst { it.key == key }
                        val from = dragFrom
                        draggingKey = null
                        dragDirection = 0
                        dragOffset = 0f
                        dragFrom = -1
                        if (from >= 0 && to >= 0 && from != to) onMove(from, to)
                    },
                )
            }
        }
    }
}

@Composable
private fun QueueRow(
    entry: QueueEntry,
    dragging: Boolean,
    modifier: Modifier,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val track = entry.track
    val isCurrent = entry.isCurrent
    val start by rememberUpdatedState(onDragStart)
    val dragBy by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onDragEnd)
    val shape = RoundedCornerShape(22.dp)
    val lift by animateFloatAsState(if (dragging) 1f else 0f, GamutMotion.pop, label = "row-lift")
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp)
            .graphicsLayer {
                val s = 1f + 0.035f * lift
                scaleX = s
                scaleY = s
            }.shadow(10.dp * lift.coerceAtLeast(0f), shape)
            .background(
                when {
                    dragging -> lerp(LocalCoverPalette.current.base, ink(), 0.12f)
                    isCurrent -> ink(0.1f)
                    else -> Color.Transparent
                },
                shape,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .bounceClickable { onPlay() }
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SheetCover(track.albumArtUrl, size = 52.dp, shape = RoundedCornerShape(14.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                if (isCurrent) {
                    Text(
                        "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.sp,
                        color = ink(0.55f),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExplicitMark(track.isExplicit, ink(0.6f))
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                        color = ink(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ink(0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!isCurrent) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).bounceClickable { onRemove() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(TablerIcons.Close, "Remove from queue", tint = ink(0.55f), modifier = Modifier.size(20.dp))
            }
        }
        Box(
            Modifier
                .size(44.dp)
                .pointerInput(entry.key) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val grabbed = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        if (grabbed != null) {
                            start()
                            try {
                                drag(grabbed.id) { change ->
                                    val dy = change.positionChange().y
                                    change.consume()
                                    dragBy(dy)
                                }
                            } finally {
                                end()
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(TablerIcons.GripVertical, "Drag to reorder", tint = ink(0.5f), modifier = Modifier.size(18.dp))
        }
    }
}
