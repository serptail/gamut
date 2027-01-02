package com.gamut.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val GamutSheetShape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)

private val SheetTopGap = 8.dp

private const val SheetMaxFraction = 0.8f
private val ShortWindow = 600.dp

private class SheetBounds {
    var windowHeight by mutableIntStateOf(0)
    var handleHeight by mutableIntStateOf(0)
}

private fun Modifier.probeSheetWindow(bounds: SheetBounds): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        if (constraints.hasBoundedHeight) bounds.windowHeight = constraints.maxHeight
        bounds.handleHeight = placeable.height
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

private fun Modifier.capSheetHeight(
    bounds: SheetBounds,
    reservedTopPx: Int,
    shortWindow: Dp,
): Modifier =
    layout { measurable, constraints ->
        val window = if (bounds.windowHeight > 0) bounds.windowHeight else constraints.maxHeight
        val tallest =
            if (window > shortWindow.roundToPx()) {
                minOf(window - reservedTopPx, (window * SheetMaxFraction).toInt())
            } else {
                window - reservedTopPx
            }
        val room = (tallest - bounds.handleHeight).coerceAtLeast(0)
        val maxHeight = if (constraints.hasBoundedHeight) minOf(constraints.maxHeight, room) else room
        val placeable = measurable.measure(constraints.copy(maxHeight = maxOf(maxHeight, constraints.minHeight)))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CappedModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = GamutSheetShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = contentColorFor(containerColor),
    scrollable: Boolean = false,
    dragHandle: (@Composable () -> Unit)? = { BottomSheetDefaults.DragHandle() },
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val reservedTopPx = WindowInsets.safeDrawing.getTop(density) + with(density) { SheetTopGap.roundToPx() }
    val bounds = remember { SheetBounds() }
    val handleSlot: (@Composable () -> Unit)? =
        if (dragHandle == null) {
            null
        } else {
            { Box(Modifier.probeSheetWindow(bounds)) { dragHandle() } }
        }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetMaxWidth = sheetMaxWidth,
        shape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
        dragHandle = handleSlot,
    ) {
        val capped = Modifier.fillMaxWidth().capSheetHeight(bounds, reservedTopPx, ShortWindow)
        if (scrollable) {
            Column(capped.verticalScroll(rememberScrollState()), content = content)
        } else {
            Column(capped, content = content)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamutSheet(
    onDismiss: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape: Shape = GamutSheetShape,
    dragHandle: (@Composable () -> Unit)? = null,
    scrollable: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalCoverPalette.current
    val wide = isWideLayout()
    val edge = wideEdgeMargin()
    val bottomMargin = tvVerticalMargin()
    CappedModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = shape,
        containerColor = palette.base,
        contentColor = palette.onBase,
        sheetMaxWidth = Dp.Unspecified,
        scrollable = scrollable,
        dragHandle = {
            CoverTheme(palette) {
                if (dragHandle != null) {
                    dragHandle()
                } else {
                    Box(
                        Modifier
                            .padding(top = 14.dp, bottom = 10.dp)
                            .size(width = 44.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(palette.onBase.copy(alpha = 0.28f)),
                    )
                }
            }
        },
    ) {
        CoverTheme(palette) {
            CompositionLocalProvider(LocalFocusLive provides true) {
                EnterFocusOnTv()
                val trail = remember { Animatable(1f) }
                LaunchedEffect(Unit) { trail.animateTo(0f, GamutMotion.drift) }
                val follow = Modifier.fillMaxWidth().graphicsLayer { translationY = trail.value * 36.dp.toPx() }
                if (wide) {
                    Column(follow.padding(start = edge, end = edge, bottom = bottomMargin)) { content() }
                } else {
                    Column(follow) { content() }
                }
            }
        }
    }
}
