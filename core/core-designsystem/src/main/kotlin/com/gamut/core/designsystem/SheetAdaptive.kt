package com.gamut.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun SheetColumns(
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
    startWeight: Float = 1f,
    endWeight: Float = 1f,
    start: @Composable ColumnScope.() -> Unit,
    end: @Composable ColumnScope.() -> Unit,
) {
    if (isWideLayout()) {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing * 2)) {
            Column(Modifier.weight(startWeight), verticalArrangement = Arrangement.spacedBy(spacing), content = start)
            Column(Modifier.weight(endWeight), verticalArrangement = Arrangement.spacedBy(spacing), content = end)
        }
    } else {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
            start()
            end()
        }
    }
}

@Composable
fun rememberSheetTileColumns(): Int =
    when (rememberListColumns()) {
        3 -> 4
        2 -> 3
        else -> 2
    }

@Composable
fun <T> SheetTileGrid(
    items: List<T>,
    modifier: Modifier = Modifier,
    columns: Int = rememberSheetTileColumns(),
    spacing: Dp = 12.dp,
    tile: @Composable (item: T, modifier: Modifier) -> Unit,
) {
    val perRow = columns.coerceAtLeast(1)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
        items.chunked(perRow).forEach { rowItems ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                rowItems.forEach { item -> tile(item, Modifier.weight(1f).fillMaxHeight()) }
                repeat(perRow - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
