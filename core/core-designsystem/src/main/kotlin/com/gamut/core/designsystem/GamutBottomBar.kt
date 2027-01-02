package com.gamut.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.pow

val GamutBottomBarTabsHeight = 54.dp

data class BottomBarItem(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean = false,
    val onClick: (() -> Unit)? = null,
)

@Composable
fun GamutBottomBar(
    items: List<BottomBarItem>,
    modifier: Modifier = Modifier,
    position: (() -> Float)? = null,
    nowPlaying: @Composable () -> Unit = {},
) {
    val hairline = ink(0.08f)
    val markerColor = ink()
    val settled = animateFloatAsState(items.indexOfFirst { it.selected }.coerceAtLeast(0).toFloat(), GamutMotion.snap, label = "bar-marker")
    val place = position ?: { settled.value }
    Column(modifier.fillMaxWidth()) {
        nowPlaying()
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(GamutBottomBarTabsHeight)
                    .drawBehind {
                        val y = 0.5.dp.toPx()
                        drawLine(hairline, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    Modifier
                        .widthIn(max = AdaptiveLayout.BottomBarTabsMaxWidth)
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .tabMarker(items.size, markerColor, place),
                ) {
                    items.forEachIndexed { index, item -> BottomBarTab(item, { place() - index }, Modifier.weight(1f)) }
                }
            }
        }
    }
}

private fun Modifier.tabMarker(
    count: Int,
    color: Color,
    position: () -> Float,
): Modifier =
    drawBehind {
        if (count == 0) return@drawBehind
        val step = size.width / count
        val rest = MarkerWidth.toPx()
        val p = position()
        val left = MotionMath.spanStart(p, MARKER_ELASTICITY) * step + (step - rest) / 2f
        val right = MotionMath.spanEnd(p, MARKER_ELASTICITY) * step - (step - rest) / 2f
        val width = right - left
        val height = MarkerHeight.toPx() * (rest / width).pow(MARKER_THINNING)
        drawRoundRect(color, Offset(left, 0f), Size(width, height), CornerRadius(height / 2f))
    }

private val MarkerWidth = 22.dp
private val MarkerHeight = 3.dp
private const val MARKER_ELASTICITY = 0.7f
private const val MARKER_THINNING = 0.3f
private const val TAB_LIFT = 0.1f

@Composable
private fun BottomBarTab(
    item: BottomBarItem,
    away: () -> Float,
    modifier: Modifier,
) {
    val tint by animateColorAsState(if (item.selected) ink() else ink(0.45f), tween(200), label = "bar-tint")
    Box(
        modifier
            .fillMaxHeight()
            .then(if (item.onClick != null) Modifier.pressScale(onClick = item.onClick, scaleDown = 0.92f) else Modifier),
    ) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                item.icon,
                null,
                tint = tint,
                modifier =
                    Modifier.size(21.dp).graphicsLayer {
                        val near = 1f - abs(away()).coerceAtMost(1f)
                        scaleX = 1f + TAB_LIFT * near
                        scaleY = scaleX
                    },
            )
            Spacer(Modifier.height(2.dp))
            Text(item.label, color = tint, style = MaterialTheme.typography.labelMedium, fontSize = 10.5.sp)
        }
    }
}

@Composable
fun navRailWidth(): Dp = if (isTv()) 120.dp else 88.dp

@Composable
fun GamutNavRail(
    items: List<BottomBarItem>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .width(navRailWidth())
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items.forEach { item ->
            NavRailItem(item)
            Spacer(Modifier.height(if (isTv()) 12.dp else 8.dp))
        }
    }
}

@Composable
private fun NavRailItem(item: BottomBarItem) {
    val tv = isTv()
    val tint by animateColorAsState(if (item.selected) ink() else ink(0.55f), tween(200), label = "rail-tint")
    val pill by animateColorAsState(if (item.selected) ink(0.14f) else Color.Transparent, tween(200), label = "rail-pill")
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .widthIn(min = if (tv) 100.dp else 64.dp, max = navRailWidth() - 8.dp)
            .heightIn(min = if (tv) 84.dp else 60.dp)
            .clip(shape)
            .background(pill)
            .pressScale(onClick = { item.onClick?.invoke() }, scaleDown = 0.94f, haptics = item.onClick != null, focusCorner = 22.dp)
            .semantics {
                selected = item.selected
                role = Role.Tab
            }.padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(item.icon, null, tint = tint, modifier = Modifier.size(if (tv) 30.dp else 24.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            item.label,
            color = tint,
            style = MaterialTheme.typography.labelMedium,
            fontSize = if (tv) 13.sp else 11.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
